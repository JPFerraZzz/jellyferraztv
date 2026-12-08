package org.jellyfin.androidtv.ui.search

import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.Button
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.settings.compat.SettingsViewModel
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

private val KEYS = ('A'..'Z').map { it.toString() } + ('0'..'9').map { it.toString() }
private val ACCENT = Color(0xFFC084FC)
private val KEY_SHAPE = RoundedCornerShape(6.dp)

/** Pesquisa ao estilo Netflix: teclado a esquerda, resultados a direita a cada letra. */
@Composable
fun FerrazSearch(initialQuery: String) {
	val api = koinInject<ApiClient>()
	val userRepository = koinInject<UserRepository>()
	val navigationRepository = koinInject<NavigationRepository>()
	val settingsViewModel = koinActivityViewModel<SettingsViewModel>()
	val scope = rememberCoroutineScope()
	val user by userRepository.currentUser.collectAsState()
	val seerr = remember(user) { SeerrClient(api, user?.id) }

	var query by rememberSaveable { mutableStateOf(initialQuery) }
	var library by remember { mutableStateOf(emptyList<BaseItemDto>()) }
	var external by remember { mutableStateOf(emptyList<SeerrResult>()) }
	var searching by remember { mutableStateOf(false) }
	var seerrFailed by remember { mutableStateOf(false) }
	var confirm by remember { mutableStateOf<Int?>(null) }
	var requested by remember { mutableStateOf(emptySet<Int>()) }
	var message by remember { mutableStateOf("") }
	val firstKey = remember { FocusRequester() }

	LaunchedEffect(Unit) { runCatching { firstKey.requestFocus() } }

	LaunchedEffect(query, seerr) {
		confirm = null
		message = ""
		val term = query.trim()
		if (term.isEmpty()) {
			library = emptyList()
			external = emptyList()
			searching = false
			return@LaunchedEffect
		}
		searching = true
		delay(300.milliseconds)

		library = runCatching {
			withContext(Dispatchers.IO) {
				api.itemsApi.getItems(
					searchTerm = term,
					includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
					recursive = true,
					limit = 30,
				).content.items
			}
		}.onFailure { Timber.w(it, "Library search failed") }.getOrDefault(emptyList())
		ensureActive()

		val found = runCatching { seerr.search(term) }.onFailure { Timber.w(it, "Seerr search failed") }
		ensureActive()
		seerrFailed = found.isFailure
		// O que ja esta disponivel aparece em cima
		external = found.getOrDefault(emptyList()).filter { it.status != 5 }
		searching = false
	}

	Row(
		Modifier
			.fillMaxSize()
			.background(Color(0xFF0B0620))
			.padding(top = 24.dp, start = 32.dp),
	) {
		Column(Modifier.width(246.dp).focusGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
			Text(
				text = query.ifEmpty { "Pesquisar" },
				color = if (query.isEmpty()) Color(0x88FFFFFF) else Color.White,
				fontSize = 22.sp,
				maxLines = 1,
				modifier = Modifier.padding(bottom = 8.dp),
			)
			KEYS.chunked(6).forEachIndexed { row, keys ->
				Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
					keys.forEachIndexed { column, key ->
						Key(
							label = key,
							modifier = Modifier
								.width(37.dp)
								.then(if (row == 0 && column == 0) Modifier.focusRequester(firstKey) else Modifier),
						) { query += key.lowercase() }
					}
				}
			}
			Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
				Key("Espaço", Modifier.width(119.dp)) { if (query.isNotEmpty()) query += " " }
				Key("Apagar", Modifier.width(119.dp)) { query = query.dropLast(1) }
			}
			Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
				Key("Início", Modifier.width(119.dp)) { navigationRepository.navigate(Destinations.home, replace = true) }
				Key("Definições", Modifier.width(119.dp)) { settingsViewModel.show() }
			}
		}

		Column(
			Modifier
				.fillMaxSize()
				.padding(start = 24.dp)
				.verticalScroll(rememberScrollState()),
			verticalArrangement = Arrangement.spacedBy(8.dp),
		) {
			if (message.isNotEmpty()) Text(message, color = ACCENT, fontSize = 14.sp)

			if (query.isBlank()) {
				Text("Escreve para procurar filmes e séries.", color = Color(0x88FFFFFF))
				return@Column
			}

			if (library.isNotEmpty()) {
				Title("Disponíveis")
				LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 24.dp)) {
					items(library, key = { it.id }) { item ->
						Poster(
							url = item.itemImages[ImageType.PRIMARY]?.getUrl(api, maxHeight = 300),
							title = item.name.orEmpty(),
							subtitle = item.productionYear?.toString().orEmpty(),
						) { navigationRepository.navigate(Destinations.itemDetails(item.id)) }
					}
				}
			} else if (!searching) {
				Text("Não há nada disponível com esse nome.", color = Color.White)
			}

			if (external.isNotEmpty()) {
				Title("Existe no Seerr (carrega para pedir)")
				LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 24.dp)) {
					items(external, key = { "${it.mediaType}-${it.tmdbId}" }) { result ->
						val pending = result.status in 2..4 || result.tmdbId in requested
						Poster(
							url = result.posterUrl,
							title = result.title,
							subtitle = when {
								pending -> "Já pedido"
								confirm == result.tmdbId -> "OK outra vez para pedir"
								else -> result.year
							},
						) {
							when {
								pending -> message = "${result.title} já foi pedido."
								confirm != result.tmdbId -> {
									confirm = result.tmdbId
									message = "Carrega outra vez para pedir ${result.title}."
								}

								else -> scope.launch {
									confirm = null
									val ok = runCatching { seerr.request(result) }.getOrDefault(false)
									if (ok) requested = requested + result.tmdbId
									message = if (ok) "Pedido enviado: ${result.title}" else "Não foi possível pedir ${result.title}."
								}
							}
						}
					}
				}
			} else if (seerrFailed && !searching) {
				Text("O Seerr não respondeu.", color = Color(0x88FFFFFF))
			}

			if (searching) Text("A procurar...", color = Color(0x88FFFFFF))
		}
	}
}

@Composable
private fun Title(text: String) = Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)

@Composable
private fun Key(label: String, modifier: Modifier, onClick: () -> Unit) = Button(
	onClick = onClick,
	modifier = modifier,
	shape = KEY_SHAPE,
	contentPadding = PaddingValues(0.dp),
) { Text(label, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 13.sp, maxLines = 1) }

@Composable
private fun Poster(url: String?, title: String, subtitle: String, onClick: () -> Unit) = Button(
	onClick = onClick,
	shape = KEY_SHAPE,
	contentPadding = PaddingValues(4.dp),
) {
	Column(Modifier.width(104.dp)) {
		AsyncImage(
			modifier = Modifier.width(104.dp).height(156.dp),
			url = url,
			aspectRatio = 2f / 3f,
			scaleType = ImageView.ScaleType.CENTER_CROP,
		)
		Text(title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
		Text(subtitle, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
	}
}
