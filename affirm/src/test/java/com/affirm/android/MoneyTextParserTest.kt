package com.affirm.android

import android.text.SpannableStringBuilder
import com.google.common.truth.Truth.assertThat
import org.joda.money.CurrencyUnit
import org.joda.money.Money
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class MoneyTextParserTest {

    private lateinit var originalLocale: Locale

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun usTypingAndEditingWholeDollarAmounts() {
        assertTypingAndEditing(Locale.US)
    }

    @Test
    fun germanyTypingAndEditingWholeDollarAmounts() {
        assertTypingAndEditing(Locale.GERMANY)
    }

    @Test
    fun franceTypingAndEditingWholeDollarAmounts() {
        assertTypingAndEditing(Locale.FRANCE)
    }

    @Test
    fun usParsesFormattedAmountWithoutInflatingCents() {
        assertParsesDisplayedAmount(Locale.US)
    }

    @Test
    fun germanyParsesFormattedAmountWithoutInflatingCents() {
        assertParsesDisplayedAmount(Locale.GERMANY)
    }

    @Test
    fun franceParsesFormattedAmountWithoutInflatingCents() {
        assertParsesDisplayedAmount(Locale.FRANCE)
    }

    private fun assertTypingAndEditing(locale: Locale) {
        Locale.setDefault(locale)
        val parser = MoneyTextParser()
        val editable = SpannableStringBuilder()

        typeDigits(parser, editable, "1")
        assertWholeDollarAmount(parser, editable, 1)
        assertThat(editable.toString()).doesNotContain(fractionalSuffix(locale))
        if (locale == Locale.US) {
            assertThat(editable.toString()).isEqualTo("$1")
        }

        typeDigits(parser, editable, "2")
        assertWholeDollarAmount(parser, editable, 12)
        if (locale == Locale.US) {
            assertThat(editable.toString()).isEqualTo("$12")
        }

        typeDigits(parser, editable, "34")
        assertWholeDollarAmount(parser, editable, 1234)
        if (locale == Locale.US) {
            assertThat(editable.toString()).isEqualTo("$1,234")
        }

        deleteLastCharacter(parser, editable)
        assertWholeDollarAmount(parser, editable, 123)

        deleteLastCharacter(parser, editable)
        assertWholeDollarAmount(parser, editable, 12)

        typeDigits(parser, editable, "0")
        assertWholeDollarAmount(parser, editable, 120)
    }

    private fun assertParsesDisplayedAmount(locale: Locale) {
        Locale.setDefault(locale)
        val parser = MoneyTextParser()
        val formattedWithCents = Money.ofMajor(CurrencyUnit.USD, 1).format(false)

        assertThat(parser.getRaw(formattedWithCents)).isEqualTo(usd(1))
        assertThat(parser.getRawText(formattedWithCents).toString()).isEqualTo("1")

        val formattedThousands = Money.ofMajor(CurrencyUnit.USD, 1234).format(false)
        assertThat(parser.getRaw(formattedThousands)).isEqualTo(usd(1234))
        assertThat(parser.getRawText(formattedThousands).toString()).isEqualTo("1234")
    }

    private fun typeDigits(
        parser: MoneyTextParser,
        editable: SpannableStringBuilder,
        digits: String
    ) {
        for (digit in digits) {
            editable.append(digit)
            parser.afterTextChanged(editable)
        }
    }

    private fun deleteLastCharacter(parser: MoneyTextParser, editable: SpannableStringBuilder) {
        if (editable.isNotEmpty()) {
            editable.delete(editable.length - 1, editable.length)
            parser.afterTextChanged(editable)
        }
    }

    private fun assertWholeDollarAmount(
        parser: MoneyTextParser,
        editable: SpannableStringBuilder,
        expectedMajor: Int
    ) {
        val displayed = editable.toString()
        assertThat(parser.getRaw(displayed)).isEqualTo(usd(expectedMajor))
        assertThat(parser.getRawText(displayed).toString()).isEqualTo(expectedMajor.toString())
        assertThat(digitCharacters(displayed)).isEqualTo(expectedMajor.toString())
    }

    private fun fractionalSuffix(locale: Locale): String {
        return if (locale == Locale.US) ".00" else ",00"
    }

    private fun digitCharacters(input: String): String {
        return input.filter { Character.isDigit(it) }
    }

    private fun usd(major: Int): Money {
        return Money.ofMajor(CurrencyUnit.USD, major.toLong())
    }
}
