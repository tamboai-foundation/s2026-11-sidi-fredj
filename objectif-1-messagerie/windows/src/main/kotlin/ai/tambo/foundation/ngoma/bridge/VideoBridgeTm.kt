package ai.tambo.foundation.ngoma.bridge

import ai.tambo.foundation.ngoma.models.Comment
import ai.tambo.foundation.ngoma.models.CommentLike
import ai.tambo.foundation.ngoma.models.Media
import ai.tambo.foundation.ngoma.models.Post
import ai.tambo.foundation.ngoma.models.PostLike
import ai.tambo.foundation.ngoma.models.User
import ai.tambo.foundation.ngoma.ui.ME
import ai.tambo.tmodeler.field.media.TFile
import ai.tambo.tmodeler.field.operation.and
import ai.tambo.tmodeler.field.operation.eq
import ai.tambo.tmodeler.field.operation.unaryMinus
import ai.tambo.tmodeler.flow.TFlow
import ai.tambo.tmodeler.ms.ext.filter
import ai.tambo.tmodeler.ms.ext.lazy
import ai.tambo.tmodeler.scheduler.TGate

/** Bridge TModeler des publications et de leurs interactions principales. */
class VideoBridgeTm {
    private val pageSize = 50
    private val postFlow = TFlow(Post.tms, TFlow.Mode.AUTO, pageSize)

    /**
     * Expose les publications via un TFlow en mode automatique ; l’ordre décroissant
     * sur `publishedAt` est appliqué dans la requête TModeler.
     */
    val posts: TFlow<Post>
        get() = postFlow

    // Charge les pages du flux sur le thread de données ; AUTO enchaîne les pages.
    init {
        TGate.data {
            postFlow.load(
                query = { manager, table ->
                    manager.with(table)
                        .lazy()
                        .order(-table.publishedAt)
                        .sub(pageSize, 0)
                        .build()
                },
                onLoaded = {},
            )
        }
    }

    /**
     * Crée une publication avec ou sans média. Le fichier est encapsulé dans un
     * Media uniquement s'il est fourni ; l'auteur est l'utilisateur de ME.
     */
    fun publish(caption: String, file: String? = null) {
        TGate.data {
            val author = currentUser()
            val media = file?.takeIf { it.isNotBlank() }?.let { path ->
                Media().apply {
                    // TODO: vérifier avec le Lead (R1) que le sélecteur fournit un chemin String compatible avec TFile.
                    file_ = TFile(path)
                }.also { it.save() }
            }

            Post().apply {
                author_ = author
                caption_ = caption
                if (media != null) media_ = media
                publishedAt_ = System.currentTimeMillis().toInt()
            }.save()
        }
    }

    /**
     * Modifie la légende seulement si l'utilisateur courant est l'auteur.
     * Le marqueur `edited` n'est activé que si le texte a réellement changé.
     */
    fun editPost(postId: Long, caption: String) {
        TGate.data {
            val post = Post.tms.get(postId)
            requireAuthor(post, currentUser())

            if (post.caption_ != caption) {
                post.caption_ = caption
                post.edited_ = true
                post.update()
            }
        }
    }

    /**
     * Supprime une publication uniquement pour son auteur, ainsi que ses likes,
     * commentaires et likes de commentaires avant de supprimer la publication.
     */
    fun removePost(postId: Long) {
        TGate.data {
            val post = Post.tms.get(postId)
            requireAuthor(post, currentUser())

            val postLikeTable = PostLike.tms.lambda
            PostLike.tms.with(postLikeTable)
                .lazy()
                .filter(postLikeTable.post eq post)
                .build()
                .forEach { it.delete() }

            // TODO: déléguer à CommentStore quand R5 sera disponible
            // TODO: vérifier avec le Lead (R1) les noms des relations de Comment et CommentLike.
            val commentTable = Comment.tms.lambda
            val comments = Comment.tms.with(commentTable)
                .lazy()
                .filter(commentTable.post eq post)
                .build()

            comments.forEach { comment ->
                val commentLikeTable = CommentLike.tms.lambda
                CommentLike.tms.with(commentLikeTable)
                    .lazy()
                    .filter(commentLikeTable.comment eq comment)
                    .build()
                    .forEach { it.delete() }
                comment.delete()
            }

            post.delete()
        }
    }

    /**
     * Bascule le like de l'utilisateur courant pour une publication ; une requête
     * filtrée sur publication et utilisateur garantit l'unicité du couple.
     */
    fun toggleLike(postId: Long) {
        TGate.data {
            val post = Post.tms.get(postId)
            val user = currentUser()
            val likeTable = PostLike.tms.lambda
            val existingLikes = PostLike.tms.with(likeTable)
                .lazy()
                .filter((likeTable.post eq post) and (likeTable.user eq user))
                .build()

            if (existingLikes.isNotEmpty()) {
                existingLikes.forEach { it.delete() }
            } else {
                PostLike().apply {
                    post_ = post
                    user_ = user
                    createdAt_ = System.currentTimeMillis().toInt()
                }.save()
            }
        }
    }

    /** Résout ME par son identifiant local TModeler dans le thread de données. */
    private fun currentUser(): User = User.tms.get(ME.toLong())

    /** Refuse l'action si la relation auteur n'est pas résolue ou ne désigne pas ME. */
    private fun requireAuthor(post: Post, user: User) {
        check(post.author.available() && post.author_.id == user.id) {
            "Seul l'auteur de la publication peut effectuer cette action."
        }
    }
}