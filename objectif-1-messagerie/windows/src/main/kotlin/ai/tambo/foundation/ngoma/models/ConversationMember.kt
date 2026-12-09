package ai.tambo.foundation.ngoma.models

import ai.tambo.tmodeler.field.advanced.BoolField
import ai.tambo.tmodeler.field.advanced.ModelField
import ai.tambo.tmodeler.field.common.IntField
import ai.tambo.tmodeler.field.common.TextField
import ai.tambo.tmodeler.field.media.FileField
import ai.tambo.tmodeler.model.TMignore
import ai.tambo.tmodeler.model.TModel
import ai.tambo.tmodeler.ms.Tms



class ConversationMember : TModel<ConversationMember>() {
    var conversation = ModelField(Conversation::class)
    var user         = ModelField(User::class)
    var pinned       = BoolField().default(false)
    var muted        = BoolField().default(false)
    var archived     = BoolField().default(false)
    var unread       = IntField().default(0)

    @TMignore var conversation_ by conversation
    @TMignore var user_         by user
    @TMignore var pinned_       by pinned
    @TMignore var muted_        by muted
    @TMignore var archived_     by archived
    @TMignore var unread_       by unread

    companion object {
        val tms by lazy { Tms(ConversationMember::class) }
    }
}