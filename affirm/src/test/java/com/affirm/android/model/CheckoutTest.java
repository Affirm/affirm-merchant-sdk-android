package com.affirm.android.model;

import android.os.Parcel;

import com.affirm.android.CheckoutFactory;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

@RunWith(RobolectricTestRunner.class)
public class CheckoutTest {

    private static final String expectCheckout = "{\"items\":{\"wheel\":{\"display_name\":\"Great Deal Wheel\",\"sku\":\"wheel\",\"unit_price\":100000,\"qty\":1,\"item_url\":\"http://merchant.com/great_deal_wheel\",\"item_image_url\":\"http://www.image.com/111\",\"categories\":[[\"Apparel\",\"Pants\"],[\"Mens\",\"Apparel\",\"Pants\"]]}},\"currency\":\"USD\",\"shipping\":{\"address\":{\"street1\":\"333 Kansas st\",\"city\":\"San Francisco\",\"region1_code\":\"CA\",\"postal_code\":\"94103\",\"country\":\"USA\"},\"name\":{\"full\":\"John Smith\"}},\"billing\":{\"address\":{\"street1\":\"333 Kansas st\",\"city\":\"San Francisco\",\"region1_code\":\"CA\",\"postal_code\":\"94103\",\"country\":\"USA\"},\"name\":{\"full\":\"John Smith\"}},\"shipping_amount\":100000,\"tax_amount\":10000,\"total\":110000,\"metadata\":{\"entity_name\":\"internal-sub_brand-name\",\"shipping_type\":\"UPS Ground\",\"webhook_session_id\":\"ABC123\"},\"checkoutMode\":\"STANDARD\"}";

    private static final String CALLBACK_URL = "https://merchant.com/shipping-and-totals";

    private final Gson gson = new GsonBuilder()
            .registerTypeAdapterFactory(AffirmAdapterFactory.create())
            .create();

    @Test
    public void testCheckoutToJson() {
        final Checkout checkout = CheckoutFactory.create();
        assertEquals(gson.toJson(checkout), expectCheckout);
    }

    @Test
    public void testNullMetadata() {
        final Checkout checkout = CheckoutFactory.createWithMetadata(null);
        assertNull(checkout.metadata());
        assertFalse(gson.toJsonTree(checkout).getAsJsonObject().has("metadata"));
    }

    @Test
    public void testMetadataRejectsUnsupportedValues() {
        final Map<String, Object> flight = new HashMap<>();
        flight.put("date_start", new Date());
        final Map<String, Object> metadata = new HashMap<>();
        metadata.put("itinerary", Collections.singletonList(flight));
        try {
            Checkout.builder().setMetadata(metadata);
        } catch (IllegalArgumentException e) {
            assertEquals("Unsupported value at metadata.itinerary[0].date_start: java.util.Date",
                    e.getMessage());
            return;
        }
        throw new AssertionError("Expected IllegalArgumentException");
    }

    @Test
    public void testMetadataRejectsNaN() {
        try {
            Checkout.builder().setMetadata(Collections.singletonMap("rate", Double.NaN));
        } catch (IllegalArgumentException e) {
            assertEquals("Unsupported value at metadata.rate: NaN", e.getMessage());
            return;
        }
        throw new AssertionError("Expected IllegalArgumentException");
    }

    @Test
    public void testNestedMetadataSurvivesParcel() {
        final Checkout checkout = CheckoutFactory.createWithItinerary();
        final Parcel parcel = Parcel.obtain();
        try {
            checkout.writeToParcel(parcel, 0);
            parcel.setDataPosition(0);
            final Checkout restored = AutoValue_Checkout.CREATOR.createFromParcel(parcel);
            assertEquals(checkout, restored);
            assertEquals(gson.toJsonTree(checkout), gson.toJsonTree(restored));
        } finally {
            parcel.recycle();
        }
    }

    @Test
    public void testCheckoutWithAccountLinkingIdToJson() {
        final JsonObject json = gson.toJsonTree(checkoutWithAccountLinkingId()).getAsJsonObject();
        assertEquals("link_123", json.get("account_linking_id").getAsString());
    }

    @Test
    public void testCheckoutWithoutAccountLinkingIdOmitsField() {
        final Checkout checkout = CheckoutFactory.create();
        assertNull(checkout.accountLinkingId());
        final JsonObject json = gson.toJsonTree(checkout).getAsJsonObject();
        assertFalse(json.has("account_linking_id"));
    }

    @Test
    public void testAccountLinkingIdSurvivesParcel() {
        final Parcel parcel = Parcel.obtain();
        try {
            checkoutWithAccountLinkingId().writeToParcel(parcel, 0);
            parcel.setDataPosition(0);
            final Checkout restored = AutoValue_Checkout.CREATOR.createFromParcel(parcel);
            assertEquals("link_123", restored.accountLinkingId());
        } finally {
            parcel.recycle();
        }
    }

    private static Checkout checkoutWithAccountLinkingId() {
        return Checkout.builder()
                .setItems(new HashMap<>())
                .setShippingAmount(0)
                .setTaxAmount(0)
                .setTotal(BigDecimal.valueOf(10.0))
                .setSendShippingAddresses(false)
                .setAccountLinkingId("link_123")
                .build();
    }

    @Test
    public void testBuilderDefaultsToStandardMode() {
        final Checkout checkout = CheckoutFactory.create();
        assertEquals(Checkout.CheckoutMode.STANDARD, checkout.checkoutMode());
        assertNull(checkout.shippingAndTotalsCallbackUrl());
    }

    @Test
    public void testCreateExpressCheckout() {
        final Checkout checkout = CheckoutFactory.createExpress();
        assertEquals(Checkout.CheckoutMode.EXPRESS, checkout.checkoutMode());
        assertEquals("order-123", checkout.orderId());
        assertEquals(CALLBACK_URL, checkout.shippingAndTotalsCallbackUrl());
        assertEquals("100000", checkout.metadata().get("subtotal"));
        assertNull(checkout.shippingAddress());
    }

    @Test
    public void testExpressCheckoutSurvivesParcel() {
        final Checkout checkout = CheckoutFactory.createExpress();
        final Parcel parcel = Parcel.obtain();
        checkout.writeToParcel(parcel, 0);
        parcel.setDataPosition(0);
        final Checkout restored = AutoValue_Checkout.CREATOR.createFromParcel(parcel);
        parcel.recycle();

        assertEquals(checkout, restored);
    }

    @Test
    public void testExpressRequiresOrderId() {
        final IllegalStateException e = assertIllegalState(
                () -> expressBuilder().setOrderId(null).build());
        assertEquals("Express Checkout requires orderId", e.getMessage());

        assertIllegalState(() -> expressBuilder().setOrderId("").build());
    }

    @Test
    public void testExpressRequiresCallbackUrl() {
        final IllegalStateException e = assertIllegalState(
                () -> expressBuilder().setShippingAndTotalsCallbackUrl(null).build());
        assertEquals("Express Checkout requires shippingAndTotalsCallbackUrl", e.getMessage());

        assertIllegalState(() -> expressBuilder().setShippingAndTotalsCallbackUrl("").build());
    }

    @Test
    public void testExpressRequiresItems() {
        final IllegalStateException e = assertIllegalState(
                () -> expressBuilder().setItems(new HashMap<>()).build());
        assertEquals("Express Checkout requires items", e.getMessage());
    }

    @Test
    public void testExpressRequiresSubtotal() {
        final Map<String, String> metadata = new HashMap<>();
        metadata.put("entity_name", "internal-sub_brand-name");
        final IllegalStateException e = assertIllegalState(
                () -> expressBuilder().setMetadata(metadata).build());
        assertEquals("Express Checkout requires metadata[\"subtotal\"]", e.getMessage());

        assertIllegalState(
                () -> expressBuilder().setMetadata(null).build());

        metadata.put("subtotal", "");
        assertIllegalState(() -> expressBuilder().setMetadata(metadata).build());
    }

    @Test
    public void testExpressRequiresStringSubtotal() {
        final Map<String, Object> metadata = new HashMap<>();
        metadata.put("subtotal", 100000);
        final IllegalStateException e = assertIllegalState(
                () -> expressBuilder().setMetadata(metadata).build());
        assertEquals("Express Checkout requires metadata[\"subtotal\"]", e.getMessage());
    }

    @Test
    public void testExpressReportsAllMissingFields() {
        final IllegalStateException e = assertIllegalState(() -> expressBuilder()
                .setOrderId(null)
                .setShippingAndTotalsCallbackUrl(null)
                .setItems(new HashMap<>())
                .setMetadata(null)
                .build());
        assertEquals("Express Checkout requires orderId, shippingAndTotalsCallbackUrl, items, "
                + "metadata[\"subtotal\"]", e.getMessage());
    }

    @Test
    public void testExpressDoesNotRequireShipping() {
        final Checkout checkout = expressBuilder().build();
        assertNull(checkout.shippingAddress());
    }

    @Test
    public void testStandardStillRequiresShipping() {
        try {
            Checkout.builder()
                    .setItems(CheckoutFactory.expressItems())
                    .setTotal(BigDecimal.ZERO)
                    .setShippingAmount(BigDecimal.ZERO)
                    .setTaxAmount(BigDecimal.ZERO)
                    .build();
        } catch (NullPointerException e) {
            assertEquals("Null shipping", e.getMessage());
            return;
        }
        throw new AssertionError("Expected NullPointerException");
    }

    @Test
    public void testStandardCheckoutSkipsExpressValidation() {
        final Checkout checkout = Checkout.builder()
                .setItems(new HashMap<>())
                .setSendShippingAddresses(false)
                .setTotal(BigDecimal.ZERO)
                .setShippingAmount(BigDecimal.ZERO)
                .setTaxAmount(BigDecimal.ZERO)
                .build();
        assertEquals(Checkout.CheckoutMode.STANDARD, checkout.checkoutMode());
    }

    private static IllegalStateException assertIllegalState(Runnable runnable) {
        try {
            runnable.run();
        } catch (IllegalStateException e) {
            return e;
        }
        throw new AssertionError("Expected IllegalStateException");
    }

    private static Checkout.Builder expressBuilder() {
        return Checkout.builder()
                .setCheckoutMode(Checkout.CheckoutMode.EXPRESS)
                .setItems(CheckoutFactory.expressItems())
                .setOrderId("order-123")
                .setShippingAndTotalsCallbackUrl(CALLBACK_URL)
                .setMetadata(CheckoutFactory.expressMetadata())
                .setTotal(BigDecimal.ZERO)
                .setShippingAmount(BigDecimal.ZERO)
                .setTaxAmount(BigDecimal.ZERO);
    }
}
