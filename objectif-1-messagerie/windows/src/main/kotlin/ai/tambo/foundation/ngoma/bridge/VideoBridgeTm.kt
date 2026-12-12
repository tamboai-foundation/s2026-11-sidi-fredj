package ai.tambo.foundation.ngoma.bridge

import ai.tambo.foundation.ngoma.models.Media
import ai.tambo.foundation.ngoma.models.Post as PostModel
import ai.tambo.foundation.ngoma.models.PostLike
import ai.tambo.foundation.ngoma.models.User
import ai.tambo.tmodeler.field.operation.eq
import ai.tambo.tmodeler.field.operation.unaryMinus
import ai.tambo.tmodeler.ms.ext.*
import ai.tambo.tmodeler.scheduler.TGate
import ai.tambo.tmodeler.scheduler.TmsScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking

/** Publications et mentions « j'aime » persistées avec TModeler. */
class VideoBridgeTm(
    private val commentStore: CommentStore = CommentStore(),
) : VideoBridge {

    private val feed = MutableStateFlow<List<Post>>(emptyList())

    /**
     * L'interface VideoBridge impose un StateFlow ; son contenu est alimenté par une requête
     * TModeler triée en base, puis actualisé après chaque opération sur les publications.
     */
    override val posts: StateFlow<List<Post>> = feed

    init {
        TGate.data { refreshPosts() }
    }

    /** Cherche l'utilisateur de la session dans le contexte de données TModeler. */
    context(TmsScope)
    private fun currentUser(): User? = User.tms.get(CurrentUser.id.toLong())

    /**
     * Recharge le fil par une requête triée en base, puis calcule les likes à partir
     * des lignes PostLike plutôt que d'un compteur enregistré sur Post.
     */
    context(TmsScope)
    private fun refreshPosts() {
        val rows = PostModel.tms.build { order(-it.publishedAt) }
        feed.value = rows.map { toScreen(it) }
    }

    /**
     * Convertit une publication persistée en modèle d'affichage ; les relations facultatives
     * ne sont lues qu'après available(), et les identifiants de likes viennent de PostLike.
     */
    context(TmsScope)
    private fun toScreen(post: PostModel): Post {
        check(post.author.available()) { "La publication ${post._id_} n'a pas d'auteur disponible." }
        val mediaPath = if (post.media.available()) MediaStorage.pathOf(post.media_) else ""
        val likes = PostLike.tms.build { filter(it.post eq post) }
            .map { like ->
                check(like.user.available()) { "Le like ${like._id_} n'a pas d'utilisateur disponible." }
                like.user_.uiId
            }
            .toSet()

        return Post(
            id = post._id_,
            authorId = post.author_.uiId,
            caption = post.caption_,
            mediaPath = mediaPath,
            time = post.publishedAt_.toLong(),
            edited = post.edited_,
            likes = likes,
        )
    }

    /**
     * Crée un média uniquement si un chemin non vide est fourni, puis enregistre la publication.
     * Une légende seule est valide ; un chemin fourni mais introuvable produit une erreur explicite.
     */
    override fun publish(caption: String, mediaPath: String?): Post {
        val created = runBlocking {
            TGate.dataResult<Post?>(null) {
                val author = checkNotNull(currentUser()) { "Aucun utilisateur n'est connecté." }
                val media: Media? = mediaPath
                    ?.takeIf { it.isNotBlank() }
                    ?.let { path ->
                        checkNotNull(MediaStorage.save(path)) { "Le fichier média est introuvable : $path" }
                    }

                val post = PostModel()
                post.author_ = author
                post.caption_ = caption.trim()
                if (media != null) post.media_ = media
                post.publishedAt_ = System.currentTimeMillis()
                post.save()

                refreshPosts()
                toScreen(post)
            }
        }
        return checkNotNull(created) { "La publication n'a pas pu être créée." }
    }

    /**
     * Modifie la légende seulement si la publication existe et que l'utilisateur connecté
     * en est l'auteur ; le drapeau edited ne change que si la légende a effectivement changé.
     */
    override fun editPost(postId: Long, caption: String) {
        TGate.data {
            val post = PostModel.tms.get(postId) ?: return@data
            if (!post.author.available() || post.author_._id_ != CurrentUser.id.toLong()) return@data

            val cleanCaption = caption.trim()
            if (post.caption_ != cleanCaption) {
                post.caption_ = cleanCaption
                post.edited_ = true
                post.update()
                refreshPosts()
            }
        }
    }

    /**
     * Supprime une publication uniquement pour son auteur, ainsi que ses likes et tous
     * ses commentaires/likes de commentaires via CommentStore avant de retirer le post.
     */
    override fun removePost(postId: Long) {
        TGate.data {
            val post = PostModel.tms.get(postId) ?: return@data
            if (!post.author.available() || post.author_._id_ != CurrentUser.id.toLong()) return@data

            PostLike.tms.build { filter(it.post eq post) }.forEach { it.delete() }
            commentStore.removeAllOf(post)
            val media = if (post.media.available()) post.media_ else null
            post.delete()
            if (media != null) {
                java.io.File(MediaStorage.pathOf(media)).delete()
                media.delete()
            }
            refreshPosts()
        }
    }

    /**
     * Bascule le like de l'utilisateur connecté ; la recherche sur le couple post/utilisateur
     * avant création évite les doublons, et retire toutes les lignes existantes en cas de retrait.
     */
    override fun toggleLike(postId: Long) {
        TGate.data {
            val post = PostModel.tms.get(postId) ?: return@data
            val user = currentUser() ?: return@data
            val existing = PostLike.tms.build {
                filter((it.post eq post) and (it.user eq user))
            }

            if (existing.isEmpty()) {
                val like = PostLike()
                like.post_ = post
                like.user_ = user
                like.createdAt_ = System.currentTimeMillis()
                like.save()
            } else {
                existing.forEach { it.delete() }
            }
            refreshPosts()
        }
    }

    /** Délègue la lecture des commentaires et réponses au store R5. */
    override fun comments(postId: Long): StateFlow<List<PostComment>> =
        commentStore.comments(postId)

    /** Délègue la création d'un commentaire ou d'une réponse au store R5. */
    override fun addComment(postId: Long, text: String, parentId: Long?) =
        commentStore.add(postId, text, parentId)

    /** Délègue la modification d'un commentaire et sa vérification d'auteur au store R5. */
    override fun editComment(commentId: Long, text: String) =
        commentStore.edit(commentId, text)

    /** Délègue la suppression douce d'un commentaire et sa vérification d'auteur au store R5. */
    override fun removeComment(commentId: Long) =
        commentStore.remove(commentId)

    /** Délègue la bascule du like d'un commentaire au store R5. */
    override fun toggleCommentLike(commentId: Long) =
        commentStore.toggleLike(commentId)
}
