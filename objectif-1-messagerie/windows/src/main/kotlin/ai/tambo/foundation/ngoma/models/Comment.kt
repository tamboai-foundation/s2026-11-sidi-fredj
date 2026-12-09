package ai.tambo.foundation.ngoma.models

import ai.tambo.tmodeler.field.advanced.BoolField
import ai.tambo.tmodeler.field.advanced.ModelField
import ai.tambo.tmodeler.field.common.IntField
import ai.tambo.tmodeler.field.common.TextField
import ai.tambo.tmodeler.field.media.FileField
import ai.tambo.tmodeler.model.TMignore
import ai.tambo.tmodeler.model.TModel
import ai.tambo.tmodeler.ms.Tms



class Comment : TModel<Comment>() {
    var post      = ModelField(Post::class)
    var author    = ModelField(User::class)
    var parent    = ModelField(Comment::class)        // vide = commentaire ; rempli = réponse
    var text      = TextField().default("")
    var edited    = BoolField().default(false)
    var deleted   = BoolField().default(false)
    var createdAt = IntField().default(0)

    @TMignore var post_      by post
    @TMignore var author_    by author
    @TMignore var parent_    by parent
    @TMignore var text_      by text
    @TMignore var edited_    by edited
    @TMignore var deleted_   by deleted
    @TMignore var createdAt_ by createdAt

    companion object {
        val tms by lazy { Tms(Comment::class) }
    }
}