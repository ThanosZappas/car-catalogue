package gr.car_catalogue.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import gr.car_catalogue.R
import gr.car_catalogue.data.catalogue.BodyType
import gr.car_catalogue.data.catalogue.Drivetrain
import gr.car_catalogue.data.catalogue.Fuel
import gr.car_catalogue.data.catalogue.Transmission
import gr.car_catalogue.data.catalogue.enumOrNull
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** Display helpers. All user-visible words come from string resources. */
object Fmt {
    private val locale: Locale get() = Locale.getDefault()

    fun int(n: Int): String = NumberFormat.getIntegerInstance(locale).format(n)

    fun decimal(x: Double, digits: Int = 1): String =
        NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = digits
            maximumFractionDigits = digits
        }.format(x)

    /** Euro amount: whole euros when there are no cents ("€255"), else two decimals ("€116.62"). */
    fun euros(cents: Long): String {
        val f = NumberFormat.getCurrencyInstance(locale).apply { currency = Currency.getInstance("EUR") }
        if (cents % 100 == 0L) {
            f.maximumFractionDigits = 0
            f.minimumFractionDigits = 0
        }
        return f.format(cents / 100.0)
    }

    fun litres(cc: Int): String = decimal(cc / 1000.0, 1)
}

@Composable
fun yearsText(from: Int, to: Int): String =
    if (from == to) stringResource(R.string.year_single, from) else stringResource(R.string.years_span, from, to)

@Composable
fun fuelLabel(name: String?): String? = enumOrNull<Fuel>(name)?.let { stringResource(it.label) }

@Composable
fun transmissionLabel(name: String?): String? = enumOrNull<Transmission>(name)?.let { stringResource(it.label) }

@Composable
fun drivetrainLabel(name: String?): String? = enumOrNull<Drivetrain>(name)?.let { stringResource(it.label) }

@Composable
fun bodyLabel(name: String?): String? = enumOrNull<BodyType>(name)?.let { stringResource(it.label) }
