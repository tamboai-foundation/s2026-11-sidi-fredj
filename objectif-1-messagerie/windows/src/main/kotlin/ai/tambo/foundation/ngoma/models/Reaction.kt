package ai.tambo.foundation.ngoma.models

import ai.tambo.tmodeler.field.advanced.BoolField
import ai.tambo.tmodeler.field.advanced.ModelField
import ai.tambo.tmodeler.field.common.IntField
import ai.tambo.tmodeler.field.common.TextField
import ai.tambo.tmodeler.field.media.FileField
import ai.tambo.tmodeler.model.TMignore
import ai.tambo.tmodeler.model.TModel
import ai.tambo.tmodeler.ms.Tms




class Reaction : TModel<Reaction>() {
    var message = ModelField(Message::class)
    var user    = ModelField(User::class)
    var emoji   = TextField().default("")

    @TMignore var message_ by message
    @TMignore var user_    by user
    @TMignore var emoji_   by emoji

    companion object {
        val tms by lazy { Tms(Reaction::class) }
    }
}