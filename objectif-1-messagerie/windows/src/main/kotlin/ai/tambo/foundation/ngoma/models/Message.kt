package ai.tambo.foundation.ngoma.models

import ai.tambo.tmodeler.field.advanced.BoolField
import ai.tambo.tmodeler.field.advanced.ModelField
import ai.tambo.tmodeler.field.common.IntField
import ai.tambo.tmodeler.field.common.TextField
import ai.tambo.tmodeler.field.media.FileField
import ai.tambo.tmodeler.model.TMignore
import ai.tambo.tmodeler.model.TModel
import ai.tambo.tmodeler.ms.Tms




class Message : TModel<Message>() {
    var conversation = ModelField(Conversation::class)
    var author       = ModelField(User::class)
    var text         = TextField().default("")
    var replyTo      = ModelField(Message::class)     // facultatif : réponse à un autre message
    var edited       = BoolField().default(false)
    var deleted      = BoolField().default(false)
    var sentAt       = IntField().default(0)

    @TMignore var conversation_ by conversation
    @TMignore var author_       by author
    @TMignore var text_         by text
    @TMignore var replyTo_      by replyTo
    @TMignore var edited_       by edited
    @TMignore var deleted_      by deleted
    @TMignore var sentAt_       by sentAt

    companion object {
        val tms by lazy { Tms(Message::class) }
    }
}