package com.affirm.samples;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.affirm.android.Affirm;
import com.affirm.android.AffirmColor;
import com.affirm.android.AffirmLogoType;
import com.affirm.android.AffirmPromotionButton;
import com.affirm.android.AffirmRequest;
import com.affirm.android.CookiesUtil;
import com.affirm.android.HtmlPromotion;
import com.affirm.android.HtmlPromotionCallbackV2;
import com.affirm.android.Promotion;
import com.affirm.android.PromotionCallbackV2;
import com.affirm.android.PromotionWebView;
import com.affirm.android.exception.AffirmException;
import com.affirm.android.model.Address;
import com.affirm.android.model.AffirmError;
import com.affirm.android.model.AffirmErrorUi;
import com.affirm.android.model.AffirmTrack;
import com.affirm.android.model.AffirmTrackOrder;
import com.affirm.android.model.AffirmTrackProduct;
import com.affirm.android.model.Billing;
import com.affirm.android.model.CardDetails;
import com.affirm.android.model.Checkout;
import com.affirm.android.model.Currency;
import com.affirm.android.model.Item;
import com.affirm.android.model.Name;
import com.affirm.android.model.PromoPageType;
import com.affirm.android.model.Shipping;
import com.affirm.android.model.VcnReason;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainFragment extends Fragment implements Affirm.CheckoutCallbacks,
        Affirm.VcnCheckoutCallbacks, Affirm.PrequalCallbacks {

    private static final BigDecimal PRICE = BigDecimal.valueOf(1100.0);
    private AffirmRequest promoRequest;
    private AffirmRequest htmlPromoRequest;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_main, container);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ((TextView) view.findViewById(R.id.price)).setText("$" + PRICE);

        view.findViewById(R.id.checkout).setOnClickListener(v -> {
            try {
                String cass = ((EditText) view.findViewById(R.id.cass)).getText().toString();
                Affirm.startCheckout(MainFragment.this, checkoutModel(), cass, 10, false);
            } catch (Exception e) {
                Toast.makeText(getContext(), "Checkout failed, reason: " + e.toString(), Toast.LENGTH_SHORT).show();
            }
        });

        view.findViewById(R.id.vcnCheckout).setOnClickListener(v -> {
            try {
                String cass = ((EditText) view.findViewById(R.id.cass)).getText().toString();
                Affirm.startCheckout(MainFragment.this, checkoutModel(), cass, 10, true);
            } catch (Exception e) {
                Toast.makeText(getContext(), "VCN Checkout failed, reason: " + e.toString(), Toast.LENGTH_SHORT).show();
            }
        });

        view.findViewById(R.id.vcnCheckout).setOnLongClickListener(v -> {
            if (Affirm.existCachedCard()) {
                AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
                String[] items = getResources().getStringArray(R.array.vcn_checkout_new_flow_array);
                builder.setItems(items, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            try {
                                String cass = ((EditText) view.findViewById(R.id.cass)).getText().toString();
                                Affirm.startNewVcnCheckoutFlow(this, checkoutModel(), cass);
                            } catch (Exception e) {
                                Toast.makeText(getContext(), "VCN Checkout failed, reason: " + e.toString(), Toast.LENGTH_SHORT).show();
                            }
                            break;
                        case 1:
                            try {
                                String cass = ((EditText) view.findViewById(R.id.cass)).getText().toString();
                                Affirm.startVcnDisplay(this, checkoutModel(), cass);
                            } catch (Exception e) {
                                Toast.makeText(getContext(), "VCN Checkout failed, reason: " + e.toString(), Toast.LENGTH_SHORT).show();
                            }
                            break;
                        default:
                            break;
                    }
                });
                builder.setPositiveButton(com.affirm.android.R.string.never_mind, (dialog, which) -> dialog.dismiss());
                builder.show();
            } else {
                try {
                    String cass = ((EditText) view.findViewById(R.id.cass)).getText().toString();
                    Affirm.startNewVcnCheckoutFlow(this, checkoutModel(), cass);
                } catch (Exception e) {
                    Toast.makeText(getContext(), "VCN Checkout failed, reason: " + e.toString(), Toast.LENGTH_SHORT).show();
                }
            }
            return false;
        });

        view.findViewById(R.id.siteModalButton).setOnClickListener(v -> Affirm.showSiteModal(MainFragment.this, Config.MODAL_ID));

        view.findViewById(R.id.productModalButton).setOnClickListener(v -> Affirm.showProductModal(MainFragment.this, PRICE, null, PromoPageType.PRODUCT, null));

        view.findViewById(R.id.trackOrderConfirmed).setOnClickListener(v -> {
            Toast.makeText(getContext(), "Track successfully", Toast.LENGTH_SHORT).show();
            Affirm.trackOrderConfirmed(MainFragment.this, trackModel());
        });

        view.findViewById(R.id.clearCookies).setOnClickListener(v -> CookiesUtil.clearCookies(getContext()));

        view.findViewById(R.id.fragmentUsages).setOnClickListener(v -> startActivity(new Intent(getActivity(), FragmentUsagesActivity.class)));
        view.findViewById(R.id.promoList).setOnClickListener(v -> startActivity(new Intent(getActivity(), PromoListActivity.class)));
        view.findViewById(R.id.renderDemo).setOnClickListener(v -> startActivity(new Intent(getActivity(), RenderMigrationActivity.class)));
        view.findViewById(R.id.connectedAccounts).setOnClickListener(v -> startActivity(new Intent(getActivity(), ConnectedAccountsActivity.class)));
        view.findViewById(R.id.expressDemo).setOnClickListener(v -> startActivity(new Intent(getActivity(), ExpressCheckoutActivity.class)));
        view.findViewById(R.id.cameraDemo).setOnClickListener(v -> startActivity(new Intent(getActivity(), CheckoutCameraActivity.class)));

        // Option1 - Load via findViewById
        AffirmPromotionButton affirmPromotionButton1 = view.findViewById(R.id.promo);
        // Default use Button to show the promo message with configWithLocalStyling. If you want to use WebView to show the promo message. You should use configWithHtmlStyling
        affirmPromotionButton1.configWithLocalStyling(
                AffirmColor.AFFIRM_COLOR_TYPE_BLUE,
                AffirmLogoType.AFFIRM_DISPLAY_TYPE_LOGO,
                Typeface.SERIF,
                android.R.color.darker_gray,
                R.dimen.affirm_promotion_size);

        final List<Item> items = new ArrayList<>();
        items.add(Item.builder()
                .setDisplayName("Great Deal Wheel")
                .setImageUrl(
                        "http://www.m2motorsportinc.com/media/catalog/product/cache/1/thumbnail" +
                                "/9df78eab33525d08d6e5fb8d27136e95/v/e/velocity-vw125-wheels-rims.jpg")
                .setQty(1)
                .setSku("wheel")
                .setUnitPrice(BigDecimal.valueOf(1000.0))
                .setUrl("http://merchant.com/great_deal_wheel")
                .build()
        );

        Affirm.configureWithAmount(affirmPromotionButton1, PromoPageType.PRODUCT, PRICE, true, items);

        // Option2 - Initialize by new
        AffirmPromotionButton affirmPromotionButton2 = new AffirmPromotionButton(getContext());
        // You can use local or remote css file, we suggest you can deploy the css file on the server.
        String typefaceDeclaration = readFileFromAssets("typeface");
        // If you want to use WebView to show the promo message. You should use configWithHtmlStyling
        affirmPromotionButton2.configWithHtmlStyling("file:///android_asset/remote_promo.css", typefaceDeclaration);

        ((FrameLayout) view.findViewById(R.id.promo_container)).addView(affirmPromotionButton2);
        Affirm.configureWithAmount(affirmPromotionButton2, PRICE, true, items);

        // Fetch promotion, then use your own TextView to display
        TextView promotionTextView = view.findViewById(R.id.promotionTextView);


        Affirm.PromoRequestData requestData = new Affirm.PromoRequestData.Builder(PRICE, true)
                .setPageType(null)
                .setItems(items)
                .build();

        promoRequest = Affirm.fetchPromotion(requestData, promotionTextView.getTextSize(), getContext(), new PromotionCallbackV2() {
            @Override
            public void onSuccess(@NonNull Promotion promotion) {
                promotionTextView.setContentDescription(promotion.getDescription());
                promotionTextView.setText(promotion.getSpannableString());
                promotionTextView.setOnClickListener(v -> Affirm.onPromotionClick(MainFragment.this, requestData, promotion.isShowPrequal()));
            }

            @Override
            public void onFailure(@NonNull AffirmException exception) {
                Toast.makeText(getContext(), "Failed to get promo message, reason: " + exception.toString(), Toast.LENGTH_SHORT).show();
            }
        });

        PromotionWebView htmlPromotionWebView = view.findViewById(R.id.htmlPromotionWebView);
        htmlPromoRequest = Affirm.fetchHtmlPromotion(requestData, new HtmlPromotionCallbackV2() {
            @Override
            public void onSuccess(HtmlPromotion promotion) {
                htmlPromotionWebView.setContentDescription(promotion.getDescription());
                htmlPromotionWebView.loadWebData(promotion.getHtmlPromo(), "file:///android_asset/remote_promo.css", typefaceDeclaration);
                htmlPromotionWebView.setWebViewClickListener(v -> Affirm.onPromotionClick(MainFragment.this, requestData, promotion.isShowPrequal()));
            }

            @Override
            public void onFailure(@NonNull AffirmException exception) {
                Toast.makeText(getContext(), "Failed to get html promo message, reason: " + exception.toString(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        promoRequest.create();
        htmlPromoRequest.create();
    }

    @Override
    public void onStop() {
        promoRequest.cancel();
        htmlPromoRequest.cancel();
        super.onStop();
    }

    private AffirmTrack trackModel() {
        final AffirmTrackOrder affirmTrackOrder = AffirmTrackOrder.builder()
                .setStoreName("Affirm Store")
                .setCoupon("SUMMER2018")
                .setCurrency(Currency.USD)
                .setDiscount(0)
                .setPaymentMethod("Visa")
                .setRevenue(2920)
                .setShipping(534)
                .setShippingMethod("Fedex")
                .setTax(285)
                .setOrderId("T12345")
                .setTotal(3739)
                .build();

        final AffirmTrackProduct affirmTrackProduct = AffirmTrackProduct.builder()
                .setBrand("Affirm")
                .setCategory("Apparel")
                .setCoupon("SUMMER2018")
                .setName("Affirm T-Shirt")
                .setPrice(730)
                .setProductId("SKU-1234")
                .setQuantity(1)
                .setVariant("Black")
                .build();

        final List<AffirmTrackProduct> affirmTrackProducts = new ArrayList<>();
        affirmTrackProducts.add(affirmTrackProduct);

        return AffirmTrack.builder()
                .setAffirmTrackOrder(affirmTrackOrder)
                .setAffirmTrackProducts(affirmTrackProducts)
                .build();
    }

    private Checkout checkoutModel() {
        final Item item = Item.builder()
                .setDisplayName("Great Deal Wheel")
                .setImageUrl(
                        "http://www.m2motorsportinc.com/media/catalog/product/cache/1/thumbnail" +
                                "/9df78eab33525d08d6e5fb8d27136e95/v/e/velocity-vw125-wheels-rims.jpg")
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
                .setCountry("GBR")
                .setStreet1("333 Kansas st")
                .setRegion1Code("CA")
                .setPostalCode("94107")
                .build();

        final Shipping shipping = Shipping.builder().setAddress(address).setName(name).build();
        final Billing billing = Billing.builder().setAddress(address).setName(name).build();

        // More details on https://docs.affirm.com/affirm-developers/reference/the-metadata-object
        final Map<String, Object> metadata = new HashMap<>();
        metadata.put("webhook_session_id", "ABC123");
        metadata.put("shipping_type", "UPS Ground");
        metadata.put("entity_name", "internal-sub_brand-name");
        metadata.put("BOPIS", false);
        metadata.put("itinerary", itinerary());

        return Checkout.builder()
                .setOrderId("55555")
                .setItems(items)
                .setBilling(billing)
                .setShipping(shipping)
                .setShippingAmount(BigDecimal.valueOf(0.0))
                .setTaxAmount(BigDecimal.valueOf(100.0))
                .setTotal(PRICE)
                .setCurrency(Currency.GBP)
                .setMetadata(metadata)
                .build();
    }

    // Travel merchants must send the itinerary, one map per segment, even for a single segment:
    // https://docs.affirm.com/developers/reference/the-itinerary-object
    // Times are UTC in ISO 8601 without milliseconds, amounts are in cents.
    private static List<Map<String, Object>> itinerary() {
        final List<Map<String, Object>> travelers = Arrays.asList(
                traveler("John Smith", "1954-12-26"),
                traveler("Jane Smith", "1955-11-22"));

        final Map<String, Object> addOns = new HashMap<>();
        addOns.put("trip_insurance", 5300);
        addOns.put("seat_upgrade", 2500);

        final Map<String, Object> outbound = new HashMap<>();
        outbound.put("type", "flight");
        outbound.put("sku", "a9dladiak");
        outbound.put("display_name", "MIA-DCA");
        outbound.put("flight_number", "UA110");
        outbound.put("origin", "MIA");
        outbound.put("destination", "DCA");
        outbound.put("date_start", "2026-12-11T12:07:00Z");
        outbound.put("date_end", "2026-12-11T15:21:00Z");
        outbound.put("num_travelers", travelers.size());
        outbound.put("travelers", travelers);
        outbound.put("add-ons", addOns);

        final Map<String, Object> inbound = new HashMap<>();
        inbound.put("type", "flight");
        inbound.put("sku", "a9dladiak");
        inbound.put("display_name", "DCA-MIA");
        inbound.put("flight_number", "UA111");
        inbound.put("origin", "DCA");
        inbound.put("destination", "MIA");
        inbound.put("date_start", "2026-12-18T09:15:00Z");
        inbound.put("date_end", "2026-12-18T12:30:00Z");
        inbound.put("num_travelers", travelers.size());
        inbound.put("travelers", travelers);

        final Map<String, Object> roomDetails = new HashMap<>();
        roomDetails.put("night_rate", 19993);
        roomDetails.put("room_type", "suite");
        roomDetails.put("num_adults", 2);
        roomDetails.put("num_children", 0);
        roomDetails.put("num_beds", 1);

        final Map<String, Object> hotel = new HashMap<>();
        hotel.put("type", "hotel");
        hotel.put("sku", "124blksn3");
        hotel.put("display_name", "The Grand Hotel & Beach Club");
        hotel.put("management", "ZZzz Hotels");
        hotel.put("brand", "The Grand");
        hotel.put("location", "123 Main St, Washington, DC, 20001, US");
        hotel.put("date_start", "2026-12-11T20:00:00Z");
        hotel.put("date_end", "2026-12-18T16:00:00Z");
        hotel.put("num_rooms", 1);
        hotel.put("room_details", roomDetails);
        hotel.put("num_travelers", travelers.size());
        hotel.put("discount_rates", false);
        hotel.put("loyalty_program", true);

        return Arrays.asList(outbound, hotel, inbound);
    }

    private static Map<String, Object> traveler(String name, String dob) {
        final Map<String, Object> traveler = new HashMap<>();
        traveler.put("name", name);
        traveler.put("dob", dob);
        return traveler;
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        if (Affirm.handleCheckoutData(this, requestCode, resultCode, data)) {
            return;
        }

        if (Affirm.handleVcnCheckoutData(this, requestCode, resultCode, data)) {
            return;
        }

        if (Affirm.handlePrequalData(this, requestCode, resultCode, data)) {
            return;
        }

        super.onActivityResult(requestCode, resultCode, data);
    }

    // - Affirm.CheckoutCallbacks
    @Override
    public void onAffirmCheckoutSuccess(@NonNull String token) {
        Toast.makeText(getContext(), "Checkout token: " + token, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onAffirmCheckoutCancelled() {
        Toast.makeText(getContext(), "Checkout Cancelled", Toast.LENGTH_LONG).show();
    }

    @Override
    public void onAffirmCheckoutError(@Nullable String message) {
        onAffirmCheckoutError(message, null);
    }

    @Override
    public void onAffirmCheckoutError(@Nullable String message,
                                      @Nullable AffirmError error) {
        final AffirmErrorUi ui = error != null ? error.ui() : null;
        if (ui != null && ui.main() != null) {
            Toast.makeText(getContext(), ui.main() + "\n" + ui.sub(), Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(getContext(), "Checkout Error: " + message, Toast.LENGTH_LONG).show();
        }
    }

    // - Affirm.VcnCheckoutCallbacks
    @Override
    public void onAffirmVcnCheckoutCancelled() {
        Toast.makeText(getContext(), "Vcn Checkout Cancelled", Toast.LENGTH_LONG).show();
    }

    @Override
    public void onAffirmVcnCheckoutCancelledReason(@NonNull VcnReason vcnReason) {
        Toast.makeText(getContext(), "Vcn Checkout Cancelled: " + vcnReason.toString(), Toast.LENGTH_LONG).show();
    }

    @Override
    public void onAffirmVcnCheckoutError(@Nullable String message) {
        Toast.makeText(getContext(), "Vcn Checkout Error: " + message, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onAffirmVcnCheckoutSuccess(@NonNull CardDetails cardDetails) {
        Toast.makeText(getContext(), "Vcn Checkout Card: " + cardDetails.toString(), Toast.LENGTH_LONG).show();
    }

    // - Prequal
    @Override
    public void onAffirmPrequalError(@Nullable String message) {
        Toast.makeText(getContext(), "Prequal Error: " + message, Toast.LENGTH_LONG).show();
    }

    private String readFileFromAssets(String fileName) {
        StringBuilder returnString = new StringBuilder();
        InputStream fIn = null;
        InputStreamReader isr = null;
        BufferedReader input = null;
        try {
            fIn = getResources().getAssets().open(fileName);
            isr = new InputStreamReader(fIn);
            input = new BufferedReader(isr);
            String line;
            while ((line = input.readLine()) != null) {
                returnString.append(line);
            }
        } catch (Exception e) {
            e.getMessage();
        } finally {
            try {
                if (isr != null)
                    isr.close();
                if (fIn != null)
                    fIn.close();
                if (input != null)
                    input.close();
            } catch (Exception e2) {
                e2.getMessage();
            }
        }
        return returnString.toString();
    }
}
