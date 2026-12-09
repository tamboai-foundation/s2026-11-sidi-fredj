package ai.tambo.foundation.ngoma.models

import ai.tambo.tmodeler.field.advanced.BoolField
import ai.tambo.tmodeler.field.advanced.ModelField
import ai.tambo.tmodeler.field.common.IntField
import ai.tambo.tmodeler.field.common.TextField
import ai.tambo.tmodeler.field.media.FileField
import ai.tambo.tmodeler.model.TMignore
import ai.tambo.tmodeler.model.TModel
import ai.tambo.tmodeler.ms.Tms



class Post : TModel<Post>() {
    var author      = ModelField(User::class)
    var caption     = TextField().default("")
    var media       = ModelField(Media::class)        // facultatif : vide = légende seule
    var edited      = BoolField().default(false)
    var publishedAt = IntField().default(0)

    @TMignore var author_      by author
    @TMignore var caption_     by caption
    @TMignore var media_       by media
    @TMignore var edited_      by edited
    @TMignore var publishedAt_ by publishedAt

    companion object {
        val tms by lazy { Tms(Post::class) }
    }
}