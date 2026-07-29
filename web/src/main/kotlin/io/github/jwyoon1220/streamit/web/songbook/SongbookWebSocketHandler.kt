package io.github.jwyoon1220.streamit.web.songbook

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketSession
import org.springframework.web.socket.handler.TextWebSocketHandler
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

@Component
class SongbookWebSocketHandler : TextWebSocketHandler() {

    private val log = LoggerFactory.getLogger(SongbookWebSocketHandler::class.java)
    private val sessionsByChzzkId = ConcurrentHashMap<String, CopyOnWriteArraySet<WebSocketSession>>()

    override fun afterConnectionEstablished(session: WebSocketSession) {
        val chzzkId = session.uri?.query
            ?.split("&")
            ?.firstOrNull { it.startsWith("chzzkId=") }
            ?.removePrefix("chzzkId=")

        if (chzzkId.isNullOrBlank()) {
            session.close(CloseStatus.BAD_DATA.withReason("chzzkId query param required"))
            return
        }

        session.attributes["chzzkId"] = chzzkId
        sessionsByChzzkId.getOrPut(chzzkId) { CopyOnWriteArraySet() }.add(session)
        log.debug("WS connected: chzzkId={} session={}", chzzkId, session.id)
    }

    override fun afterConnectionClosed(session: WebSocketSession, status: CloseStatus) {
        val chzzkId = session.attributes["chzzkId"] as? String ?: return
        sessionsByChzzkId[chzzkId]?.remove(session)
        log.debug("WS disconnected: chzzkId={} session={}", chzzkId, session.id)
    }

    fun broadcast(chzzkId: String, payload: String) {
        val targets = sessionsByChzzkId[chzzkId] ?: return
        val msg = TextMessage(payload)
        targets.forEach { sess ->
            if (sess.isOpen) {
                try {
                    sess.sendMessage(msg)
                } catch (e: Exception) {
                    log.warn("WS send failed for session {}: {}", sess.id, e.message)
                }
            }
        }
    }
}
