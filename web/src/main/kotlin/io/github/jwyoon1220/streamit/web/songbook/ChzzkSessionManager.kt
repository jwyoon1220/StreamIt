package io.github.jwyoon1220.streamit.web.songbook

import jakarta.annotation.PreDestroy
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Lazy
import org.springframework.stereotype.Component
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages active Chzzk chat WebSocket connections per streamer.
 *
 * Each time a streamer starts accepting requests, a virtual thread connects to
 * Chzzk chat (via chzzk4j) and routes !신청곡 messages → SongbookService.
 *
 * NOTE: The chzzk4j API calls below may need adjustment to match the actual
 * library version. Verify against https://github.com/R2turnTrue/chzzk4j.
 */
@Component
class ChzzkSessionManager(
    @param:Lazy private val songbookService: SongbookService
) {
    private val log = LoggerFactory.getLogger(ChzzkSessionManager::class.java)
    private val activeSessions = ConcurrentHashMap<String, AutoCloseable>()
    private val songRequestPattern = Regex("^!신청곡\\s+(.+)", RegexOption.MULTILINE)

    fun start(chzzkId: String) {
        if (activeSessions.containsKey(chzzkId)) {
            log.debug("Chzzk session already active for {}", chzzkId)
            return
        }

        Thread.ofVirtual().name("chzzk-chat-$chzzkId").start {
            connectToChzzk(chzzkId)
        }
    }

    fun stop(chzzkId: String) {
        activeSessions.remove(chzzkId)?.runCatching { close() }
        log.info("Chzzk session stopped for {}", chzzkId)
    }

    fun isActive(chzzkId: String): Boolean = activeSessions.containsKey(chzzkId)

    @PreDestroy
    fun shutdown() {
        activeSessions.keys.toList().forEach { stop(it) }
    }

    private fun connectToChzzk(chzzkId: String) {
        /*
         * --- chzzk4j Integration ---
         * Adapt the code below to match the chzzk4j version you are using.
         * The library is at: https://github.com/R2turnTrue/chzzk4j
         *
         * Typical usage pattern (verify with actual library API):
         *
         *   val client = ChzzkClient.buildGuest()
         *   val chat = client.chat.create(
         *       ChzzkChat.Builder()
         *           .withChannelId(chzzkId)
         *           .build()
         *   )
         *   chat.addMessageListener { msg ->
         *       handleChatMessage(chzzkId, msg.content ?: return@addMessageListener, msg.profile?.nickname ?: "익명", "CHAT")
         *   }
         *   chat.addDonationListener { don ->
         *       handleChatMessage(chzzkId, don.message ?: return@addDonationListener, don.profile?.nickname ?: "익명", "DONATION")
         *   }
         *   activeSessions[chzzkId] = AutoCloseable { chat.close() }
         *   chat.connectBlocking()   // blocks until disconnected
         */
        runCatching {
            log.warn(
                "Chzzk chat connection for {} is a stub — wire up chzzk4j library here",
                chzzkId
            )
            // Register a no-op placeholder so isActive() returns true while the stub is running
            activeSessions[chzzkId] = AutoCloseable { activeSessions.remove(chzzkId) }
        }.onFailure { e ->
            log.error("Chzzk session error for {}: {}", chzzkId, e.message)
            activeSessions.remove(chzzkId)
        }
    }

    fun handleChatMessage(chzzkId: String, content: String, senderNick: String, source: String) {
        val match = songRequestPattern.find(content.trim()) ?: return
        val title = match.groupValues[1].trim().take(200)
        if (title.isBlank()) return
        runCatching {
            songbookService.requestFromChat(chzzkId, title, senderNick, source)
        }.onFailure { e ->
            log.warn("Failed to add chat song request from {} ({}): {}", senderNick, chzzkId, e.message)
        }
    }
}
