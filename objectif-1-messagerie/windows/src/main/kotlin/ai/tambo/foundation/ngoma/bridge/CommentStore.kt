package ai.tambo.foundation.ngoma.bridge

import ai.tambo.foundation.ngoma.models.Comment
import ai.tambo.foundation.ngoma.models.CommentLike
import ai.tambo.foundation.ngoma.models.Post
import ai.tambo.foundation.ngoma.models.User
import ai.tambo.tmodeler.field.operation.eq
import ai.tambo.tmodeler.field.operation.unaryPlus
import ai.tambo.tmodeler.ms.ext.*
import ai.tambo.tmodeler.scheduler.TGate
import ai.tambo.tmodeler.scheduler.TmsScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Commentaires, réponses et j'aime sur les commentaires (M1 SI, module 3). Utilisé par VideoBridgeTm. */
class CommentStore {

    /** Une liste observable par publication : l'écran se redessine quand elle change. */
    private val lists = HashMap<Long, MutableStateFlow<List<PostComment>>>()

    private fun listOfPost(postId: Long) = synchronized(lists) {
        lists.getOrPut(postId) { MutableStateFlow(emptyList()) }
    }

    // ---------- Lire ----------

    fun comments(postId: Long): StateFlow<List<PostComment>> {
        val isNew = synchronized(lists) { postId !in lists }
        val list = listOfPost(postId)
        if (isNew) TGate.data { refresh(postId) }
        return list
    }

    context(TmsScope)
    private fun refresh(postId: Long) {
        val post = Post.tms.get(postId) ?: return
        val rows = Comment.tms.build { filter(it.post eq post).order(+it._id) }
        listOfPost(postId).value = rows.map { toScreen(it, postId) }
    }

    /** Transforme un modèle Comment (base) en PostComment (ce que l'écran affiche). */
    context(TmsScope)
    private fun toScreen(comment: Comment, postId: Long): PostComment {
        val likes = CommentLike.tms.build { filter(it.comment eq comment) }
        return PostComment(
            id = comment._id_,
            postId = postId,
            authorId = comment.author_.uiId,
            text = comment.text_,
            time = comment.createdAt_,
            parentId = if (comment.parent.available()) comment.parent_._id_ else null,
            edited = comment.edited_,
            deleted = comment.deleted_,
            likes = likes.map { it.user_.uiId }.toSet(),
        )
    }

    context(TmsScope)
    private fun me(): User? = User.tms.get(CurrentUser.id.toLong())

    // ---------- Créer ----------

    fun add(postId: Long, text: String, parentId: Long? = null) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        TGate.data {
            val post = Post.tms.get(postId) ?: return@data
            val author = me() ?: return@data
            val comment = Comment()
            comment.post_ = post
            comment.author_ = author
            comment.text_ = clean
            if (parentId != null) Comment.tms.get(parentId)?.let { comment.parent_ = it }
            comment.createdAt_ = System.currentTimeMillis()
            comment.save()
            refresh(postId)
        }
    }

    // ---------- Modifier et supprimer (seulement l'auteur) ----------

    fun edit(commentId: Long, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        changeMine(commentId) {
            it.text_ = clean
            it.edited_ = true
        }
    }

    /** Suppression « douce » : la ligne reste, pour que les réponses gardent leur parent. */
    fun remove(commentId: Long) = changeMine(commentId) {
        it.text_ = ""
        it.deleted_ = true
    }

    private fun changeMine(commentId: Long, change: (Comment) -> Unit) {
        TGate.data {
            val comment = Comment.tms.get(commentId) ?: return@data
            if (comment.author_.uiId != CurrentUser.id || comment.deleted_) return@data
            change(comment)
            comment.update()
            refresh(comment.post_._id_)
        }
    }

    // ---------- J'aime ----------

    /** Ajoute mon j'aime, ou le retire s'il existe déjà. */
    fun toggleLike(commentId: Long) {
        TGate.data {
            val comment = Comment.tms.get(commentId) ?: return@data
            val me = me() ?: return@data
            val mine = CommentLike.tms.build { filter((it.comment eq comment) and (it.user eq me)) }
            if (mine.isEmpty()) {
                val like = CommentLike()
                like.comment_ = comment
                like.user_ = me
                like.createdAt_ = System.currentTimeMillis()
                like.save()
            } else {
                mine.forEach { it.delete() }
            }
            refresh(comment.post_._id_)
        }
    }

    // ---------- Pour la suppression d'une publication ----------

    /** À appeler par VideoBridgeTm avant de supprimer une publication. */
    context(TmsScope)
    fun removeAllOf(post: Post) {
        Comment.tms.build { filter(it.post eq post) }.forEach { comment ->
            CommentLike.tms.build { filter(it.comment eq comment) }.forEach { it.delete() }
            comment.delete()
        }
    }
}