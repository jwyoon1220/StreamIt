package io.github.jwyoon1220.streamit.web.songbook

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import io.github.jwyoon1220.streamit.web.songbook.dto.SpotifyTrackDto
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import java.time.Instant
import java.util.Base64
import java.util.concurrent.atomic.AtomicReference

@Component
class SpotifyClient(
    @param:Value("\${spotify.client-id:}") private val clientId: String,
    @param:Value("\${spotify.client-secret:}") private val clientSecret: String
) {
    private val log = LoggerFactory.getLogger(SpotifyClient::class.java)
    private val http = RestClient.create()
    private val mapper = ObjectMapper()
    private val tokenRef = AtomicReference<CachedToken?>(null)

    private data class CachedToken(val value: String, val expiresAt: Instant)

    private val configured get() = clientId.isNotBlank() && clientSecret.isNotBlank()

    private fun accessToken(): String {
        val cached = tokenRef.get()
        if (cached != null && Instant.now().isBefore(cached.expiresAt)) return cached.value

        val credentials = Base64.getEncoder().encodeToString("$clientId:$clientSecret".toByteArray())
        val body = http.post()
            .uri("https://accounts.spotify.com/api/token")
            .header("Authorization", "Basic $credentials")
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body("grant_type=client_credentials")
            .retrieve()
            .body(String::class.java) ?: error("Spotify token response was null")

        val node = mapper.readTree(body)
        val token = node.path("access_token").asText()
        val expiresIn = node.path("expires_in").asLong(3600L)
        tokenRef.set(CachedToken(token, Instant.now().plusSeconds(expiresIn - 60)))
        return token
    }

    fun search(query: String): List<SpotifyTrackDto> {
        if (!configured) {
            log.warn("Spotify credentials not configured")
            return emptyList()
        }
        return runCatching {
            val token = accessToken()
            val body = http.get()
                .uri("https://api.spotify.com/v1/search?q={q}&type=track&limit=10&market=KR", query)
                .header("Authorization", "Bearer $token")
                .retrieve()
                .body(String::class.java) ?: return emptyList()

            val items: JsonNode = mapper.readTree(body).path("tracks").path("items")
            items.map { track ->
                SpotifyTrackDto(
                    id = track.path("id").asText(),
                    name = track.path("name").asText(),
                    artist = track.path("artists").firstOrNull()?.path("name")?.asText() ?: "",
                    album = track.path("album").path("name").asText(),
                    coverUrl = track.path("album").path("images").firstOrNull()?.path("url")?.asText(),
                    externalUrl = track.path("external_urls").path("spotify").asText()
                )
            }
        }.getOrElse { e ->
            log.error("Spotify search failed for query='{}': {}", query, e.message)
            emptyList()
        }
    }
}
