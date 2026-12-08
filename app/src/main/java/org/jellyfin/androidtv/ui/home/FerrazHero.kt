package org.jellyfin.androidtv.ui.home

import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.Button
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.util.PlaybackHelper
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemBackdropImages
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemSortBy
import org.koin.compose.koinInject
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

private val ROTATION = 4500.milliseconds
private val BACKGROUND = Color(0xFF0B0620)

/** Destaque rotativo no topo da home, equivalente a Media Bar da web. */
@Composable
fun FerrazHero(
	visible: Boolean,
	onDown: () -> Unit,
	onSearch: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val api = koinInject<ApiClient>()
	val playbackHelper = koinInject<PlaybackHelper>()
	val navigationRepository = koinInject<NavigationRepository>()
	val context = LocalContext.current

	var items by remember { mutableStateOf(emptyList<BaseItemDto>()) }
	var index by remember { mutableIntStateOf(0) }
	val playFocus = remember { FocusRequester() }

	LaunchedEffect(Unit) {
		items = runCatching {
			withContext(Dispatchers.IO) {
				api.itemsApi.getItems(
					includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
					recursive = true,
					sortBy = setOf(ItemSortBy.RANDOM),
					imageTypes = setOf(ImageType.BACKDROP),
					fields = setOf(ItemFields.OVERVIEW),
					limit = 12,
				).content.items
			}
		}.onFailure { Timber.w(it, "Unable to load featured items") }.getOrDefault(emptyList())
		if (items.isEmpty()) onDown()
	}

	if (!visible) return
	if (items.isEmpty()) {
		Box(modifier.fillMaxSize().background(BACKGROUND))
		return
	}

	// Roda sozinho; mudar de titulo a mao recomeca a contagem
	LaunchedEffect(items, index) {
		delay(ROTATION)
		index = (index + 1) % items.size
	}
	LaunchedEffect(Unit) { runCatching { playFocus.requestFocus() } }

	val item = items[index % items.size]
	val backdrop = item.itemBackdropImages.firstOrNull()

	Box(
		modifier = modifier
			.fillMaxSize()
			.background(BACKGROUND)
			.clipToBounds()
			.focusGroup(),
	) {
		AsyncImage(
			modifier = Modifier.fillMaxSize(),
			url = backdrop?.getUrl(api, maxWidth = 1280),
			blurHash = backdrop?.blurHash,
			aspectRatio = 16f / 9f,
			scaleType = ImageView.ScaleType.CENTER_CROP,
		)
		Box(
			Modifier
				.fillMaxSize()
				.background(Brush.horizontalGradient(0f to BACKGROUND.copy(alpha = 0.9f), 0.4f to BACKGROUND.copy(alpha = 0.6f), 0.7f to Color.Transparent))
		)

		Box(
			Modifier
				.fillMaxSize()
				.background(Brush.verticalGradient(0f to Color.Transparent, 0.55f to Color.Transparent, 1f to BACKGROUND))
		)

		Column(
			modifier = Modifier
				.align(Alignment.BottomStart)
				.width(480.dp)
				.padding(start = 48.dp, bottom = 40.dp),
			verticalArrangement = Arrangement.spacedBy(8.dp),
		) {
			Text(
				text = item.name.orEmpty(),
				color = Color.White,
				fontSize = 34.sp,
				fontWeight = FontWeight.Bold,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis,
			)
			val meta = listOfNotNull(
				item.productionYear?.toString(),
				item.communityRating?.let { "★ %.1f".format(it) },
				item.officialRating,
			).joinToString("   ")
			if (meta.isNotEmpty()) Text(text = meta, color = Color(0xFFC084FC), fontSize = 13.sp)
			Text(
				text = item.overview.orEmpty(),
				color = Color(0xFFE9E5F5),
				fontSize = 13.sp,
				maxLines = 3,
				overflow = TextOverflow.Ellipsis,
			)
			Row(
				horizontalArrangement = Arrangement.spacedBy(12.dp),
				modifier = Modifier.onPreviewKeyEvent {
					if (it.type == KeyEventType.KeyDown && it.key == Key.DirectionDown) {
						onDown()
						true
					} else false
				},
			) {
				Button(
					onClick = { playbackHelper.retrieveAndPlay(item.id, false, context) },
					modifier = Modifier
						.focusRequester(playFocus)
						.onPreviewKeyEvent {
							if (it.type == KeyEventType.KeyDown && it.key == Key.DirectionLeft) {
								index = (index + items.size - 1) % items.size
								true
							} else false
						},
				) { Text(stringResource(R.string.lbl_play)) }
				Button(
					onClick = { navigationRepository.navigate(Destinations.itemDetails(item.id)) },
					modifier = Modifier.onPreviewKeyEvent {
						if (it.type == KeyEventType.KeyDown && it.key == Key.DirectionRight) {
							index = (index + 1) % items.size
							true
						} else false
					},
				) {
					Text("Mais informações")
				}
			}
			Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
				repeat(items.size) { i ->
					Box(
						Modifier
							.size(6.dp)
							.background(if (i == index % items.size) Color(0xFFC084FC) else Color(0x66FFFFFF), CircleShape)
					)
				}
			}
		}

		Button(
			onClick = onSearch,
			modifier = Modifier
				.align(Alignment.TopEnd)
				.padding(top = 24.dp, end = 40.dp),
		) { Text(stringResource(R.string.lbl_search)) }
	}
}
