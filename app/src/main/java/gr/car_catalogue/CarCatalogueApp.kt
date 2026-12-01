package gr.car_catalogue

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import gr.car_catalogue.data.AppContainer
import okio.Path.Companion.toOkioPath

class CarCatalogueApp : Application(), SingletonImageLoader.Factory {

    /** Manual dependency container: the app is small enough that a DI framework would only add weight. */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /** One image loader for logos (SVG in assets) and downloaded photos (disk cache with a size cap). */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(SvgDecoder.Factory()) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.15).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve(PHOTO_CACHE_DIR).toOkioPath())
                    .maxSizeBytes(PHOTO_CACHE_BYTES)
                    .build()
            }
            .crossfade(true)
            .build()

    companion object {
        const val PHOTO_CACHE_DIR = "photos"
        const val PHOTO_CACHE_BYTES = 150L * 1024 * 1024
    }
}
