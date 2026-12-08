package org.jellyfin.androidtv.ui.search

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.jellyfin.sdk.api.client.ApiClient
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

data class SeerrResult(
	val tmdbId: Int,
	val mediaType: String,
	val title: String,
	val year: String,
	val posterUrl: String?,
	/** Estado no Seerr: 2 pendente, 3 em processamento, 4 parcial, 5 disponivel. */
	val status: Int,
)

/**
 * Fala com o Seerr atraves do plugin Jellyfin Enhanced, tal como a web.
 * So usa a sessao do Jellyfin: a chave do Seerr fica no servidor.
 */
class SeerrClient(private val api: ApiClient, private val userId: UUID?) {
	private fun open(path: String): HttpURLConnection {
		val url = URL(api.baseUrl.orEmpty().trimEnd('/') + "/JellyfinEnhanced/jellyseerr" + path)
		return (url.openConnection() as HttpURLConnection).apply {
			connectTimeout = 10_000
			readTimeout = 20_000
			setRequestProperty("Authorization", "MediaBrowser Token=\"${api.accessToken}\"")
			userId?.let { setRequestProperty("X-Jellyfin-User-Id", it.toString().replace("-", "")) }
		}
	}

	suspend fun search(query: String): List<SeerrResult> = withContext(Dispatchers.IO) {
		val encoded = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
		val connection = open("/search?query=$encoded&page=1&language=pt-PT")
		try {
			val body = connection.inputStream.bufferedReader().use { it.readText() }
			val results = JSONObject(body).getJSONArray("results")
			(0 until results.length()).map { results.getJSONObject(it) }.mapNotNull { json ->
				val type = json.optString("mediaType")
				if (type != "movie" && type != "tv") return@mapNotNull null
				val poster = json.optString("posterPath").takeIf { it.startsWith("/") }
				SeerrResult(
					tmdbId = json.getInt("id"),
					mediaType = type,
					title = json.optString("title").ifEmpty { json.optString("name") },
					year = json.optString("releaseDate").ifEmpty { json.optString("firstAirDate") }.take(4),
					posterUrl = poster?.let { "https://image.tmdb.org/t/p/w342$it" },
					status = json.optJSONObject("mediaInfo")?.optInt("status") ?: 0,
				)
			}
		} finally {
			connection.disconnect()
		}
	}

	suspend fun request(result: SeerrResult): Boolean = withContext(Dispatchers.IO) {
		val body = JSONObject().put("mediaType", result.mediaType).put("mediaId", result.tmdbId)
		if (result.mediaType == "tv") body.put("seasons", "all")

		val connection = open("/request")
		try {
			connection.requestMethod = "POST"
			connection.doOutput = true
			connection.setRequestProperty("Content-Type", "application/json")
			connection.outputStream.use { it.write(body.toString().toByteArray()) }
			connection.responseCode in 200..299
		} finally {
			connection.disconnect()
		}
	}
}
