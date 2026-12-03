package com.affirm.android;

import com.affirm.android.model.Address;
import com.affirm.android.model.Billing;
import com.affirm.android.model.Checkout;
import com.affirm.android.model.Currency;
import com.affirm.android.model.Item;
import com.affirm.android.model.Name;
import com.affirm.android.model.Shipping;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class CheckoutFactory {

    public static Checkout create() {
        final Item item = Item.builder()
                .setDisplayName("Great Deal Wheel")
                .setImageUrl("http://www.image.com/111")
                .setQty(1)
                .setSku("wheel")
                .setUnitPrice(BigDecimal.valueOf(1000.0))
                .setUrl("http://merchant.com/great_deal_wheel")
                .setCategories(Arrays.asList(
                        Arrays.asList("Apparel", "Pants"),
                        Arrays.asList("Mens", "Apparel", "Pants")
                ))
                .build();

        final Map<String, Item> items = new HashMap<>();
        items.put("wheel", item);

        final Name name = Name.builder().setFull("John Smith").build();
        final Address address = Address.builder()
                .setCity("San Francisco")
                .setCountry("USA")
                .setStreet1("333 Kansas st")
                .setRegion1Code("CA")
                .setPostalCode("94103")
                .build();

        final Shipping shipping = Shipping.builder().setAddress(address).setName(name).build();
        final Billing billing = Billing.builder().setAddress(address).setName(name).build();

        final Map<String, String> metadata = new HashMap<>();
        metadata.put("webhook_session_id", "ABC123");
        metadata.put("shipping_type", "UPS Ground");
        metadata.put("entity_name", "internal-sub_brand-name");

        return Checkout.builder()
                .setItems(items)
                .setBilling(billing)
                .setShipping(shipping)
                .setShippingAmount(BigDecimal.valueOf(1000.0))
                .setTaxAmount(BigDecimal.valueOf(100.0))
                .setTotal(BigDecimal.valueOf(1100.0))
                .setMetadata(metadata)
                .setCurrency(Currency.USD)
                .build();
    }

    public static Map<String, Item> expressItems() {
        final Item item = Item.builder()
                .setDisplayName("Great Deal Wheel")
                .setImageUrl("http://www.image.com/111")
                .setQty(1)
                .setSku("wheel")
                .setUnitPrice(BigDecimal.valueOf(1000.0))
                .setUrl("http://merchant.com/great_deal_wheel")
                .build();

        final Map<String, Item> items = new HashMap<>();
        items.put("wheel", item);
        return items;
    }

    public static Map<String, String> expressMetadata() {
        final Map<String, String> metadata = new HashMap<>();
        metadata.put("subtotal", "100000");
        return metadata;
    }

    public static Checkout createExpress() {
        return Checkout.createExpressCheckout(
                expressItems(),
                "order-123",
                "https://merchant.com/shipping-and-totals",
                expressMetadata());
    }

    public static Map<String, Object> itineraryMetadata() {
        final Map<String, Object> flight = new HashMap<>();
        flight.put("type", "flight");
        flight.put("sku", "a9dladiak");
        flight.put("flight_number", "UA110");
        flight.put("origin", "MIA");
        flight.put("destination", "DCA");
        flight.put("date_start", "2019-12-11T12:07");
        flight.put("date_end", "2019-12-11T15:21");
        flight.put("num_travelers", 1);

        final Map<String, Object> metadata = new HashMap<>();
        metadata.put("entity_name", "internal-sub_brand-name");
        metadata.put("itinerary", Collections.singletonList(flight));
        return metadata;
    }

    public static Checkout createWithMetadata(Map<String, ?> metadata) {
        final Checkout standard = create();
        return Checkout.builder()
                .setItems(standard.items())
                .setShipping(standard.shippingAddress())
                .setShippingAmount(BigDecimal.valueOf(1000.0))
                .setTaxAmount(BigDecimal.valueOf(100.0))
                .setTotal(BigDecimal.valueOf(1100.0))
                .setMetadata(metadata)
                .setCurrency(Currency.USD)
                .build();
    }

    public static Checkout createWithItinerary() {
        return createWithMetadata(itineraryMetadata());
    }

    public static Checkout createWithoutMetadata() {
        final Item item = Item.builder()
                .setDisplayName("Great Deal Wheel")
                .setImageUrl("http://www.image.com/111")
                .setQty(1)
                .setSku("wheel")
                .setUnitPrice(BigDecimal.valueOf(1000.0))
                .setUrl("http://merchant.com/great_deal_wheel")
                .setCategories(Arrays.asList(
                        Arrays.asList("Apparel", "Pants"),
                        Arrays.asList("Mens", "Apparel", "Pants")))
                .build();

        final Map<String, Item> items = new HashMap<>();
        items.put("wheel", item);

        final Name name = Name.builder().setFull("John Smith").build();
        final Address address = Address.builder()
                .setCity("San Francisco")
                .setCountry("USA")
                .setStreet1("333 Kansas st")
                .setRegion1Code("CA")
                .setPostalCode("94103")
                .build();

        final Shipping shipping = Shipping.builder().setAddress(address).setName(name).build();
        final Billing billing = Billing.builder().setAddress(address).setName(name).build();

        return Checkout.builder()
                .setItems(items)
                .setBilling(billing)
                .setShipping(shipping)
                .setShippingAmount(BigDecimal.valueOf(1000.0))
                .setTaxAmount(BigDecimal.valueOf(100.0))
                .setTotal(BigDecimal.valueOf(1100.0))
                .setCurrency(Currency.USD)
                .build();
    }
}
