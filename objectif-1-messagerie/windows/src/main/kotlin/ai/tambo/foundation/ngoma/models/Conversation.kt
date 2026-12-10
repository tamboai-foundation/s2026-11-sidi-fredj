package ai.tambo.foundation.ngoma.models

import ai.tambo.tmodeler.field.advanced.BoolField
import ai.tambo.tmodeler.field.advanced.ModelField
import ai.tambo.tmodeler.field.common.IntField
import ai.tambo.tmodeler.field.common.TextField
import ai.tambo.tmodeler.field.media.FileField
import ai.tambo.tmodeler.model.TMignore
import ai.tambo.tmodeler.model.TModel
import ai.tambo.tmodeler.ms.Tms



class Conversation : TModel<Conversation>() {
    var title     = TextField().default("")
    var creator   = ModelField(User::class)
    var createdAt = IntField().default(0)

    @TMignore var title_     by title
    @TMignore var creator_   by creator
    @TMignore var createdAt_ by createdAt

    companion object {
        val tms by lazy { Tms(Conversation::class) }
    }
}