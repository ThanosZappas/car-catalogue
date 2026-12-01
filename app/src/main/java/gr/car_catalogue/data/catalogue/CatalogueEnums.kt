package gr.car_catalogue.data.catalogue

import androidx.annotation.StringRes
import gr.car_catalogue.R

/*
 * Values stored as text in the catalogue. The pipeline (tools/pipeline/vocab.py) uses the same
 * names; a unit test checks the two lists match.
 */

enum class Fuel(@StringRes val label: Int, val combustion: Boolean = true) {
    PETROL(R.string.fuel_petrol),
    DIESEL(R.string.fuel_diesel),
    /** Full and mild hybrids; the detail text says which. */
    HYBRID(R.string.fuel_hybrid),
    PLUG_IN_HYBRID(R.string.fuel_phev),
    ELECTRIC(R.string.fuel_electric, combustion = false),
    LPG(R.string.fuel_lpg),
    CNG(R.string.fuel_cng),
    HYDROGEN(R.string.fuel_hydrogen, combustion = false),
}

/** Automatic includes CVT, dual-clutch and automated manuals (no clutch pedal). */
enum class Transmission(@StringRes val label: Int) {
    MANUAL(R.string.trans_manual),
    AUTOMATIC(R.string.trans_automatic),
}

enum class Drivetrain(@StringRes val label: Int) {
    FWD(R.string.drive_fwd),
    RWD(R.string.drive_rwd),
    AWD(R.string.drive_awd),
    /** Selectable or part-time four-wheel drive, usually with low range. */
    FOUR_BY_FOUR(R.string.drive_4x4),
}

enum class BodyType(@StringRes val label: Int) {
    HATCHBACK(R.string.body_hatchback),
    SEDAN(R.string.body_sedan),
    WAGON(R.string.body_wagon),
    COUPE(R.string.body_coupe),
    CONVERTIBLE(R.string.body_convertible),
    SUV(R.string.body_suv),
    MPV(R.string.body_mpv),
    VAN(R.string.body_van),
    PICKUP(R.string.body_pickup),
}

enum class EditionKind { TRIM, EDITION }

inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? =
    name?.let { n -> enumValues<E>().firstOrNull { it.name == n } }
