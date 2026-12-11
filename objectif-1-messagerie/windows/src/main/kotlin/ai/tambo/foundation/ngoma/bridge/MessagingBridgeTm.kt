package ai.tambo.foundation.ngoma.bridge

import ai.tambo.foundation.ngoma.models.Conversation as ConversationModel
import ai.tambo.foundation.ngoma.models.ConversationMember
import ai.tambo.foundation.ngoma.models.Message as MessageModel
import ai.tambo.foundation.ngoma.models.Reaction
import ai.tambo.foundation.ngoma.models.User
import ai.tambo.tmodeler.field.operation.eq
import ai.tambo.tmodeler.field.operation.ne
import ai.tambo.tmodeler.field.operation.unaryMinus
import ai.tambo.tmodeler.field.operation.unaryPlus
import ai.tambo.tmodeler.ms.ext.*
import ai.tambo.tmodeler.scheduler.TGate
import ai.tambo.tmodeler.scheduler.TmsScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking

/** Messagerie persistée avec TModeler. */
class MessagingBridgeTm : MessagingBridge {

    private val convFeed = MutableStateFlow<List<Conversation>>(emptyList())
    private val msgLists = HashMap<Long, MutableStateFlow<List<Message>>>()

    /** Compte pour lequel la liste a été chargée. */
    private var loadedFor = -1

    override val conversations: StateFlow<List<Conversation>>
        get() {
            if (loadedFor != CurrentUser.id) {
                loadedFor = CurrentUser.id
                convFeed.value = emptyList()
                TGate.data { refreshConversations() }
            }
            return convFeed
        }

    /** Utilisateur de la session dans le contexte TModeler. */
    context(TmsScope)
    private fun currentUser(): User? = User.tms.get(CurrentUser.id.toLong())

    /** Recharge la liste des conversations du membre courant. */
    context(TmsScope)
    private fun refreshConversations() {
        val me = currentUser() ?: return
        val members = ConversationMember.tms.build { filter(it.user eq me) }
        val result = mutableListOf<Conversation>()
        for (member in members) {
            if (!member.conversation.available()) continue
            val conv = member.conversation_
            val title = computeTitle(conv, me)
            result.add(Conversation(
                id = conv._id_,
                title = title,
                unread = member.unread_.toInt(),
                pinned = member.pinned_,
                muted = member.muted_,
                archived = member.archived_,
            ))
        }
        convFeed.value = result
    }

    /** Calcule le titre affiché : pour un DM (titre vide), utilise le nom de l'autre membre. */
    context(TmsScope)
    private fun computeTitle(conv: ConversationModel, me: User): String {
        if (conv.title_.isNotBlank()) return conv.title_
        val otherMember = ConversationMember.tms.build {
            filter((it.conversation eq conv) and (it.user ne me))
        }.firstOrNull()
        return otherMember?.user_?.name_ ?: "Conversation"
    }

    /** Dernier message d'une conversation (pour l'aperçu). */
    context(TmsScope)
    private fun lastMessageModel(conversationId: Long): MessageModel? {
        return MessageModel.tms.build {
            filter(it.conversation eq ConversationModel.tms.get(conversationId)!!)
            order(-it.sentAt)
        }.firstOrNull()
    }

    /** Convertit un MessageModel en Message d'affichage. */
    context(TmsScope)
    private fun toScreen(msg: MessageModel): Message {
        check(msg.author.available()) { "Le message ${msg._id_} n'a pas d'auteur disponible." }
        val reactionsMap = Reaction.tms.build { filter(it.message eq msg) }
            .groupBy { it.emoji_ }
            .mapValues { (_, list) -> list.size }
        return Message(
            id = msg._id_,
            conversationId = msg.conversation_._id_,
            authorId = msg.author_.uiId,
            text = if (msg.deleted_) "message supprimé" else msg.text_,
            time = msg.sentAt_.toLong(),
            replyToId = if (msg.replyTo.available()) msg.replyTo_._id_ else null,
            edited = msg.edited_,
            deleted = msg.deleted_,
            reactions = reactionsMap,
        )
    }

    /** Flux de messages pour une conversation, triés par sentAt. */
    override fun messages(conversationId: Long): StateFlow<List<Message>> {
        val isNew = synchronized(msgLists) { conversationId !in msgLists }
        val list = msgLists.getOrPut(conversationId) { MutableStateFlow(emptyList()) }
        if (isNew) TGate.data { refreshMessages(conversationId) }
        return list
    }

    /** Recharge les messages d'une conversation. */
    context(TmsScope)
    private fun refreshMessages(conversationId: Long) {
        val conv = ConversationModel.tms.get(conversationId) ?: return
        val rows = MessageModel.tms.build {
            filter(it.conversation eq conv)
            order(+it.sentAt)
        }
        msgLists[conversationId]?.value = rows.map { toScreen(it) }
    }

    /** Dernier message non supprimé d'une conversation. */
    override fun lastMessage(conversationId: Long): Message? {
        return runBlocking {
            TGate.dataResult<Message?>(null) {
                val conv = ConversationModel.tms.get(conversationId) ?: return@dataResult null
                val msg = MessageModel.tms.build {
                    filter((it.conversation eq conv) and (it.deleted eq false))
                    order(-it.sentAt)
                }.firstOrNull()
                msg?.let { toScreen(it) }
            }
        }
    }

    /** Envoie un message (avec réponse optionnelle), incrémente unread des autres membres. */
    override fun send(conversationId: Long, text: String, replyToId: Long?) {
        runBlocking {
            TGate.dataResult<Message?>(null) {
                val me = checkNotNull(currentUser()) { "Aucun utilisateur n'est connecté." }
                val conv = ConversationModel.tms.get(conversationId) ?: return@dataResult null
                val clean = text.trim()
                if (clean.isEmpty()) return@dataResult null

                val msg = MessageModel()
                msg.conversation_ = conv
                msg.author_ = me
                msg.text_ = clean
                msg.sentAt_ = System.currentTimeMillis()
                if (replyToId != null) {
                    MessageModel.tms.get(replyToId)?.let { msg.replyTo_ = it }
                }
                msg.save()

                incrementUnreadOthers(conv, me)
                refreshMessages(conversationId)
                refreshConversations()
                toScreen(msg)
            }
        }
    }

    /** Incrémente unread pour tous les membres sauf l'auteur. */
    context(TmsScope)
    private fun incrementUnreadOthers(conv: ConversationModel, author: User) {
        ConversationMember.tms.build { filter((it.conversation eq conv) and (it.user ne author)) }
            .forEach { member ->
                member.unread_ = member.unread_ + 1
                member.update()
            }
    }

    /** Modifie un message : seul l'auteur peut agir. */
    override fun edit(messageId: Long, text: String) {
        TGate.data {
            val msg = MessageModel.tms.get(messageId) ?: return@data
            if (!msg.author.available() || msg.author_._id_ != CurrentUser.id.toLong()) return@data
            if (msg.deleted_) return@data

            val clean = text.trim()
            if (msg.text_ != clean) {
                msg.text_ = clean
                msg.edited_ = true
                msg.update()
                TGate.data { refreshMessages(msg.conversation_._id_) }
            }
        }
    }

    /** Supprime un message (soft delete) : seul l'auteur peut agir. */
    override fun delete(messageId: Long) {
        TGate.data {
            val msg = MessageModel.tms.get(messageId) ?: return@data
            if (!msg.author.available() || msg.author_._id_ != CurrentUser.id.toLong()) return@data
            if (msg.deleted_) return@data

            msg.text_ = ""
            msg.deleted_ = true
            msg.update()
            TGate.data { refreshMessages(msg.conversation_._id_) }
        }
    }

    /** Ajoute ou retire une réaction (une ligne par message, utilisateur, emoji). */
    override fun react(messageId: Long, emoji: String) {
        TGate.data {
            val msg = MessageModel.tms.get(messageId) ?: return@data
            val me = currentUser() ?: return@data
            val existing = Reaction.tms.build {
                filter((it.message eq msg) and (it.user eq me) and (it.emoji eq emoji))
            }

            if (existing.isEmpty()) {
                val reaction = Reaction()
                reaction.message_ = msg
                reaction.user_ = me
                reaction.emoji_ = emoji
                reaction.save()
            } else {
                existing.forEach { it.delete() }
            }
            TGate.data { refreshMessages(msg.conversation_._id_) }
        }
    }

    /** Marque la conversation comme lue pour le membre courant. */
    override fun markRead(conversationId: Long) {
        TGate.data {
            val me = currentUser() ?: return@data
            val conv = ConversationModel.tms.get(conversationId) ?: return@data
            val member = ConversationMember.tms.build {
                filter((it.conversation eq conv) and (it.user eq me))
            }.firstOrNull() ?: return@data
            if (member.unread_ > 0) {
                member.unread_ = 0
                member.update()
                TGate.data { refreshConversations() }
            }
        }
    }

    /** Épingle / dépingle la conversation pour le membre courant. */
    override fun setPinned(conversationId: Long, value: Boolean) {
        TGate.data { updateMemberFlag(conversationId) { it.pinned_ = value } }
    }

    /** Met en sourdine / réactive la conversation pour le membre courant. */
    override fun setMuted(conversationId: Long, value: Boolean) {
        TGate.data { updateMemberFlag(conversationId) { it.muted_ = value } }
    }

    /** Archive / désarchive la conversation pour le membre courant. */
    override fun setArchived(conversationId: Long, value: Boolean) {
        TGate.data { updateMemberFlag(conversationId) { it.archived_ = value } }
    }

    /** Modifie un drapeau sur le ConversationMember du membre courant. */
    context(TmsScope)
    private fun updateMemberFlag(conversationId: Long, change: (ConversationMember) -> Unit) {
        val me = currentUser() ?: return
        val conv = ConversationModel.tms.get(conversationId) ?: return
        val member = ConversationMember.tms.build {
            filter((it.conversation eq conv) and (it.user eq me))
        }.firstOrNull() ?: return
        change(member)
        member.update()
        refreshConversations()
    }

    /**
     * Les écrans envoient soit le nom d'une personne, soit un titre libre.
     * Nom trouvé : conversation à deux (sans doublon). Sinon : conversation avec ce titre.
     */
    override fun createConversation(title: String): Long {
        val clean = title.trim()
        return runBlocking {
            TGate.dataResult(0L) {
                val me = checkNotNull(currentUser()) { "Aucun utilisateur n'est connecté." }
                val other = User.tms.build { filter(it.name eq clean) }
                    .firstOrNull { it._id_ != me._id_ && !it.deleted_ }

                if (other != null) {
                    val existing = ConversationModel.tms.build { filter(it.title eq "") }.firstOrNull { conv ->
                        isMember(conv, me) && isMember(conv, other)
                    }
                    if (existing != null) return@dataResult existing._id_
                }

                val conv = ConversationModel()
                conv.title_ = if (other == null) clean else ""
                conv.creator_ = me
                conv.createdAt_ = System.currentTimeMillis()
                conv.save()

                addMember(conv, me)
                if (other != null) addMember(conv, other)

                refreshConversations()
                conv._id_
            }
        }
    }

    context(TmsScope)
    private fun isMember(conv: ConversationModel, user: User): Boolean =
        ConversationMember.tms.build { filter((it.conversation eq conv) and (it.user eq user)) }.isNotEmpty()

    context(TmsScope)
    private fun addMember(conv: ConversationModel, user: User) {
        val member = ConversationMember()
        member.conversation_ = conv
        member.user_ = user
        member.save()
    }
}