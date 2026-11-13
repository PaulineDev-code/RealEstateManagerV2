package com.openclassrooms.realestatemanagerv2.ui.composables

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.openclassrooms.realestatemanagerv2.BuildConfig
import com.openclassrooms.realestatemanagerv2.domain.model.Agent
import com.openclassrooms.realestatemanagerv2.domain.model.Photo
import com.openclassrooms.realestatemanagerv2.domain.model.PointOfInterest
import com.openclassrooms.realestatemanagerv2.domain.model.Property
import com.openclassrooms.realestatemanagerv2.domain.model.PropertyStatus
import com.openclassrooms.realestatemanagerv2.domain.model.Video

@Suppress("UnusedBoxWithConstraintsScope")
@Composable
fun DetailsContent(
    property: Property,
    innerPadding: PaddingValues, // For content padding from AppTopBar
    onPhotoClicked: (photoIndex: Int) -> Unit,
    onPhotoViewerClosed: () -> Unit,
    isPhotoViewerDisplayed: Boolean,
    selectedPhotoIndex: Int,
    onPhotoIndexChanged: (Int) -> Unit,
    onVideoClicked: (videoUrl: String) -> Unit,
    onVideoPlayerClosed: () -> Unit,
    isVideoDisplayed: Boolean,
    currentVideoUrl: String
) {
    val context = LocalContext.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
    ) {
        val mediaHeight = (maxHeight / 4f)
            .coerceIn(128.dp, 256.dp)
        // Display property details
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(8.dp)
                .verticalScroll(rememberScrollState())
        ) {
            DetailsMediaContent(
                photoList = property.media.filterIsInstance<Photo>(),
                videoList = property.media.filterIsInstance<Video>(),
                context = context,
                onPhotoDeleted = {},
                onPhotoClicked = onPhotoClicked,
                onVideoDeleted = {},
                onVideoClicked = onVideoClicked,
                mediaHeight = mediaHeight
            )
            DetailsDescriptionContent(
                description = property.description,
                modifier = Modifier
                    .padding(4.dp)
                    .widthIn(max = 480.dp)
            )
            DetailsInformationsContent(property)
            StaticMapView(
                latitude = property.latitude,
                longitude = property.longitude,
                apiKey = BuildConfig.MAPS_API_KEY,
            )
        }


        if (isVideoDisplayed && currentVideoUrl.isNotBlank()) {
            VideoPlayer(
                videoUri = currentVideoUrl,
                context = context.applicationContext,
                onClose = onVideoPlayerClosed
            )
        }
        if (isPhotoViewerDisplayed) {
            PhotoViewer(
                photos = property.media.filterIsInstance<Photo>(),
                selectedPhotoIndex = selectedPhotoIndex,
                onPhotoIndexChanged = onPhotoIndexChanged,
                onClose = onPhotoViewerClosed
            )
        }
    }
}


@ResponsiveDevices
@Composable
fun DetailsScreenPreview() {
    //Preview of the DetailsScreen in success state:
    val sampleProperty = Property(
        "1",
        "Apartment",
        300000.0,
        90.0,
        3,
        "A spacious flat in the middle of Brooklyn " + "Lorem ipsum dolor sit amet, consectetur adipiscing elit. Sed mollis, massa euismod tempor rhoncus, nulla neque luctus sapien, at mollis purus ligula in libero. Sed libero augue, consequat eu mauris a, pulvinar venenatis nunc. Donec faucibus ligula ac mattis luctus. Morbi purus urna, ullamcorper ac volutpat ac, sodales id nulla. Nunc ultrices nisi ex, eget lacinia purus suscipit congue. In quis facilisis nisl, vel pharetra leo. Vivamus mollis massa at ligula consequat lacinia eget a neque. Maecenas volutpat blandit purus luctus egestas. Donec et iaculis libero. Donec quis mi sed magna sollicitudin tempus. Etiam efficitur suscipit consequat. Integer ante nisi, placerat id orci ut, eleifend sollicitudin ipsum. Integer posuere, risus ac ultrices porta, nibh quam ultricies quam, eget lobortis magna lorem id erat. Maecenas lorem purus, varius finibus odio in, accumsan imperdiet leo.",
        listOf(
            Photo(
                "https://unsplash.com/fr/photos/edificio-in-cemento-bianco-e-blu-sotto-il-cielo-blu-durante-il-giorno-jfRrtH1hDTo",
                "façade"
            ),
            Photo(
                "https://unsplash.com/fr/photos/divano-componibile-grigio-A4U4dEuN-hw",
                "LivingRoom"
            ),
            Photo(
                "https://unsplash.com/fr/photos/une-salle-de-bain-avec-baignoire-lavabo-et-miroir--4muZDx4-dM",
                "Bathroom"
            )
        ),

        "833 Ocean Ave, Brooklyn, NY 11226, États-Unis",
        latitude = 40.652,
        longitude = -73.961,
        listOf(PointOfInterest.PHARMACY, PointOfInterest.RESTAURANT),
        PropertyStatus.Available,
        4477894645,
        null,
        Agent("1", "Will", "911", "willagent@brooklyn.com")
    )

    DetailsContent(
        property = sampleProperty,
        innerPadding = PaddingValues(0.dp),
        onPhotoClicked = {},
        onPhotoViewerClosed = {},
        isPhotoViewerDisplayed = false,
        selectedPhotoIndex = 0,
        onPhotoIndexChanged = { },
        onVideoClicked = {},
        onVideoPlayerClosed = {},
        isVideoDisplayed = false,
        currentVideoUrl = ""
    )
}