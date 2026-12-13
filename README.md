Affirm Android SDK
==================

Affirm Android SDK allows you to offer Affirm in your own app.

# Installation

Download via Gradle:
```groovy
implementation "com.affirm:affirm-android-sdk:3.0.0"
```
or Maven:
```xml
<dependency>
  <groupId>com.affirm</groupId>
  <artifactId>affirm-android-sdk</artifactId>
  <version>3.0.0</version>
</dependency>
```
Snapshots of the development version are available in [Sonatype's `snapshots` repository](https://oss.sonatype.org/content/repositories/snapshots/).

# Usage Overview

Before you can start the initialization of Affirm SDK, you must first set the AffirmSDK with your `public API key` from your sandbox [Merchant Dashboard](https://sandbox.affirm.com/dashboard). You must set this key as follows:

```java
Affirm.initialize(new Affirm.Configuration.Builder("public key")
        .setEnvironment(Affirm.Environment.SANDBOX)
        .setCountryCode(Locale.US.getISO3Country())  // Default USA
        .setLocale(Locale.US.toString())    // Default en_US
        .setName("merchant name")
        .setReceiveReasonCodes("true")
        .setLogLevel(Affirm.LOG_LEVEL_DEBUG)
        .setCheckoutRequestCode(8001)
        .setVcnCheckoutRequestCode(8002)
        .setPrequalRequestCode(8003)
        .build())
```
- `environment` can be set to `Affirm.Environment.SANDBOX` for test.
- To prevent conflicts, you can set a custom affirm's request code.

You can also set `public key` and `merchant name` after the `initialize` method
```java
    Affirm.setMerchantName("merchant name")

    Affirm.setPublicKey("public key")

    Affirm.setPublicKeyAndMerchantName("public key", "merchant name")
```

## Checkout

Checkout creation is the process in which a customer uses Affirm to pay for a purchase in your app. You can create a checkout object and launch the affirm checkout using the Checkout function


```java
final Checkout checkout = Checkout.builder()
        .setOrderId("order id")
        .setItems(items)
        .setBilling(shipping)
        .setShipping(shipping)
        .setShippingAmount(BigDecimal.valueOf(0.0))
        .setTaxAmount(BigDecimal.valueOf(100.0))
        .setTotal(BigDecimal.valueOf(1100.0))
        .setMetadata(metadata)
        .build();

Affirm.startCheckout(this, checkout, false);
//It is recommended that you round the total in the checkout request to two decimal places. Affirm SDK converts the float total to integer cents before initiating the checkout, so may round up or down depending on the decimal places. Ensure that the rounding in your app uses the same calculation across your other backend systems, otherwise, it may cause an error of 1 cent or more in the total validation on your end. 
```

- `checkout` object contains details about the order 
- `useVCN` (boolean) determines whether the checkout flow should use virtual card network to handle the checkout
    - if `true`, it will return `card info` from `VcnCheckoutCallbacks`. Be sure to override onActivityResult, then call the `handleVcnCheckoutData` method.  Please check out the example project for more information.
    ```java
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        if (Affirm.handleVcnCheckoutData(this, requestCode, resultCode, data)) {
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }
    ```
    
    ```java
    @Override
    public void onAffirmVcnCheckoutCancelled() {
        Toast.makeText(this, "Vcn Checkout Cancelled", Toast.LENGTH_LONG).show();
    }
    
    @Override
    public void onAffirmVcnCheckoutError(@Nullable String message) {
        Toast.makeText(this, "Vcn Checkout Error: " + message, Toast.LENGTH_LONG).show();
    }
    
    @Override
    public void onAffirmVcnCheckoutSuccess(@NonNull CardDetails cardDetails) {
        Toast.makeText(this, "Vcn Checkout Card: " + cardDetails.toString(), Toast.LENGTH_LONG).show();
    }
    ```
    
    - if `false`, it will return checkout `token` from `CheckoutCallbacks`. Be sure to override onActivityResult, then call the `handleCheckoutData` method.  Please refer to the example project for more information.
    ```java
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        if (Affirm.handleCheckoutData(this, requestCode, resultCode, data)) {
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }
    ```

    ```java
    @Override
    public void onAffirmCheckoutSuccess(@NonNull String token) {
        Toast.makeText(this, "Checkout token: " + token, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onAffirmCheckoutCancelled() {
        Toast.makeText(this, "Checkout Cancelled", Toast.LENGTH_LONG).show();
    }
    
    // Required. Not called if you also override the overload below.
    @Override
    public void onAffirmCheckoutError(@Nullable String message) {
        Toast.makeText(this, "Checkout Error: " + message, Toast.LENGTH_LONG).show();
    }

    // Optional.
    @Override
    public void onAffirmCheckoutError(@Nullable String message,
                                      @Nullable AffirmError error) {
        if (error != null && error.ui() != null) {
            showDialog(error.ui().main(), error.ui().sub(), error.ui().subExtra());
            return;
        }
        Toast.makeText(this, "Checkout Error: " + message, Toast.LENGTH_LONG).show();
    }
    ```

    `error.ui()` holds copy that is safe to show the customer, and is only present for the errors
    Affirm provides it for, such as an invalid shipping address, so keep the `message()` fallback.

### Checkout camera and microphone

If you offer Affirm in the UK, checkout may ask for the camera and microphone to verify the customer's identity; merchants outside the UK can skip this section. The SDK handles the WebView request and the Android permission prompt, but the SDK manifest does not declare the permissions, so add them to your **app** `AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.RECORD_AUDIO" />
<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />

<uses-feature android:name="android.hardware.camera" android:required="false" />
<uses-feature android:name="android.hardware.microphone" android:required="false" />
```

`android:required="false"` keeps Google Play from hiding your app on devices without a camera or microphone.

- If a permission is not declared, Android denies it without a prompt, the verification page receives `NotAllowedError` and checkout stays open. With logging enabled, the SDK logs a warning that lists the missing permissions.
- If you embed checkout with `CheckoutFragment` and your Activity overrides `onRequestPermissionsResult`, call `super.onRequestPermissionsResult(...)`; otherwise the SDK never receives the result and the camera request stays pending.
- Update the Data safety form in the Google Play Console to cover the camera and microphone.

### Charge authorization

Once the checkout has been successfully confirmed by the user, the AffirmCheckoutDelegate object will receive a checkout token. This token should be forwarded to your server, which should then use the token to authorize a charge on the user's account. For more details about the server integration, see our [API documentation](https://docs.affirm.com/Integrate_Affirm/Direct_API#3._Authorize_the_charge).

Note - For VCN Checkout, all actions should be done using your existing payment gateway and debit card processor using the virtual card number returned after a successful checkout.

### Connected Accounts

Connected Accounts lets returning customers skip signing in to Affirm. Complete the [merchant integration](https://docs.affirm.com/developers/docs/set-up-connected-accounts) first (including storing tokens on your backend), then:

1. Set the account linking ID on the checkout:
    ```java
    Checkout checkout = Checkout.builder()
            // ...
            .setAccountLinkingId(accountLinkingId)
            .build();
    ```
2. Ask the SDK for a PKCE code challenge and send it to your backend to obtain a session code. The matching code verifier stays inside the SDK.
    ```java
    Affirm.prepareAuth(result -> {
        if (result.status() == AffirmPrepareAuthResult.Status.PENDING) {
            // send result.codeChallenge() to your backend, which returns a session code
        }
    });
    ```
3. Pass the session code when starting checkout:
    ```java
    Affirm.startCheckout(this, checkout, null, -1, false, sessionCode);
    // or, embedded:
    Affirm.startCheckout(this, R.id.container, checkout, null, -1, false, sessionCode);
    ```

The SDK appends the session code and code verifier to the first checkout load only. Session codes are single use and expire after 60 seconds, so start checkout right after obtaining one; if the checkout reloads (for example after rotation), it continues as a normal checkout. Call `prepareAuth` again before the next checkout. `prepareAuth` calls back synchronously on the calling thread. If anything is missing or fails, checkout proceeds as a normal checkout. Only the `startCheckout` overloads that take a `sessionCode` support Connected Accounts; the VCN loan amount flow does not.

### Metadata and travel itinerary

`setMetadata` takes a `Map<String, ?>`. As with the iOS SDK, values may be strings, numbers, booleans, `null`, or maps (with string keys) and lists of those, so nested objects such as the [itinerary](https://docs.affirm.com/developers/reference/the-itinerary-object) are sent as JSON objects and arrays. Travel merchants are required to send the itinerary.

The itinerary is a list with one map per segment, e.g. each flight of a round trip. Wrap even a single segment in a list, e.g. `Collections.singletonList(flight)`:

```java
Map<String, Object> outbound = new HashMap<>();
outbound.put("type", "flight");
outbound.put("sku", "a9dladiak");
outbound.put("display_name", "MIA-DCA");
outbound.put("flight_number", "UA110");
outbound.put("origin", "MIA");
outbound.put("destination", "DCA");
outbound.put("date_start", "2026-12-11T12:07:00Z");
outbound.put("date_end", "2026-12-11T15:21:00Z");
outbound.put("num_travelers", 2);

Map<String, Object> inbound = new HashMap<>();
inbound.put("type", "flight");
inbound.put("sku", "b7kqmzpew");
inbound.put("display_name", "DCA-MIA");
inbound.put("flight_number", "UA111");
inbound.put("origin", "DCA");
inbound.put("destination", "MIA");
inbound.put("date_start", "2026-12-18T09:15:00Z");
inbound.put("date_end", "2026-12-18T12:30:00Z");
inbound.put("num_travelers", 2);

Map<String, Object> metadata = new HashMap<>();
metadata.put("entity_name", "internal-sub_brand-name");
metadata.put("itinerary", Arrays.asList(outbound, inbound));

Checkout checkout = Checkout.builder()
        // ...
        .setMetadata(metadata)
        .build();
```

- Pass dates as ISO 8601 strings, and whole numbers as `Integer` or `Long` (a `Double` is sent as `2.0`).
- Any other value type, such as a `Date` or an `org.json.JSONObject`, and `NaN` or infinite numbers throw `IllegalArgumentException`. Convert a `Date` to a string and a `JSONObject` to a `Map`.
- `Checkout.metadata()` now returns `Map<String, Object>`; cast values read from it, e.g. `(String) checkout.metadata().get("entity_name")`.

### Express Checkout

With [Express Checkout](https://docs.affirm.com/developers/docs/express-checkout), Affirm collects the customer's shipping address, then gets the shipping options, tax and total from your Shipping & Totals endpoint. Before using it, set up that endpoint as described in the Express Checkout integration guide and ask Affirm to enable Express Checkout for your merchant.

- Express Checkout is only available in the US, in USD.
- It does not support VCN: call `startCheckout` with `useVCN` set to `false`. The VCN checkout methods throw `IllegalArgumentException` for an Express checkout.

Create the checkout with `Checkout.createExpressCheckout`, passing the subtotal of the items in cents, as a string, in `metadata`:

```java
final Map<String, String> metadata = new HashMap<>();
metadata.put("subtotal", "100000");

final Checkout checkout = Checkout.createExpressCheckout(items, "order id",
        "https://merchant.com/shipping-and-totals", metadata);

Affirm.startCheckout(this, checkout, false);
```

- It throws `IllegalStateException` when the order id, the Shipping & Totals URL, the items or the subtotal are missing.
- The result comes back through `CheckoutCallbacks`, as for any other checkout.
- To set other checkout fields, use `Checkout.builder()` with `setCheckoutMode(Checkout.CheckoutMode.EXPRESS)` and `setShippingAndTotalsCallbackUrl(...)`. The builder still requires the total, shipping and tax amounts; set them to `BigDecimal.ZERO`, they are not sent.

#### Checkout button

`AffirmCheckoutButton` is a pre-styled Affirm checkout button. Add it in XML:

```xml
<com.affirm.android.AffirmCheckoutButton
    android:id="@+id/affirm_checkout_button"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    app:affirmPageType="product"
    app:affirmButtonSize="medium"
    app:affirmButtonTheme="dark"
    app:affirmButtonShape="pill"
    app:affirmButtonText="buyNow"
    app:affirmFullWidth="false" />
```

or in code:

```java
final AffirmCheckoutButton button = new AffirmCheckoutButton(context);
button.setPageType(PromoPageType.PRODUCT);
button.setSize(AffirmCheckoutButtonSize.LARGE);
button.setTheme(AffirmCheckoutButtonTheme.LIGHT);
button.setShape(AffirmCheckoutButtonShape.ROUNDED);
button.setButtonText(AffirmCheckoutButtonTextType.CHECKOUT);
button.setFullWidth(true);
```

| Attribute | Values |
| --- | --- |
| `affirmPageType` | `banner`, `cart`, `category`, `homepage`, `landing`, `payment`, `product`, `search`; sent with the button's click tracking, as in Affirm.js |
| `affirmButtonSize` | `small`, `medium` (default), `large`; also sets the height (48dp, 48dp and 64dp), so `layout_height` is ignored |
| `affirmButtonTheme` | `dark` (default), `light` |
| `affirmButtonShape` | `sharp`, `pill` (default), `rounded` |
| `affirmButtonText` | `buyNow` (default), `checkout`, `logoOnly` |
| `affirmFullWidth` | `true` to fill the width of the parent, `false` (default) to fit the content |

The button does not start checkout: set an `OnClickListener` that calls `startCheckout`. It does not disable itself either; disable it when starting checkout and enable it again in `CheckoutCallbacks`:

```java
button.setOnClickListener(v -> {
    button.setEnabled(false);
    Affirm.startCheckout(this, checkout, false);
});
```

## Promotional Messaging

Affirm promotional messaging components—payment messaging and educational modals—show customers how they can use Affirm to finance their purchases. Promos consist of promotional messaging, which appears directly in your app, and a modal, which which offers users an ability to prequalify.

### Show promotional message with `AffirmPromotionButton`

To display promotional messaging, SDK provides a `AffirmPromotionButton` class. `AffirmPromotionButton` is implemented as follows:

```xml
 <com.affirm.android.AffirmPromotionButton
    android:id="@+id/promo"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    android:layout_below="@id/price"
    android:layout_centerHorizontal="true"
    android:layout_marginTop="20dp"
    app:htmlStyling="false"
    app:affirmTextFont="@font/apercu_bold"
    app:affirmTextColor="@android:color/darker_gray"
    app:affirmTextSize="16sp"
    app:affirmColor="AffirmColorTypeBlue"
    app:affirmLogoType="AffirmDisplayTypeLogo"/>
```
or
```java
// Option1 - Load via findViewById
AffirmPromotionButton affirmPromotionButton1 = findViewById(R.id.promo);
Affirm.configureWithAmount(affirmPromotionButton1, null, PromoPageType.PRODUCT, BigDecimal.valueOf(1100.0), true);
```
or
```java
// Option2 - Initialize by new
AffirmPromotionButton affirmPromotionButton2 = new AffirmPromotionButton(this);
((FrameLayout)findViewById(R.id.promo_container)).addView(affirmPromotionButton2);
Affirm.configureWithAmount(affirmPromotionButton2, null, PromoPageType.PRODUCT, BigDecimal.valueOf(1100.0), true);
```

Configure the style of the AffirmPromotionButton

- `configWithLocalStyling` that will use the local styles. 
```
// You can custom with the AffirmColor, AffirmLogoType, Typeface, TextSize, TextColor
affirmPromotionButton2.configWithLocalStyling(
                AffirmColor.AFFIRM_COLOR_TYPE_BLUE,
                AffirmLogoType.AFFIRM_DISPLAY_TYPE_LOGO,
                ResourcesCompat.getFont(this, R.font.apercu_bold),
                android.R.color.darker_gray,
                R.dimen.affirm_promotion_size);
```

- `configWithHtmlStyling` will use html style from Affirm server. 

You can add fonts by following the steps below, so you can customize the fonts in html

1. Add a font file in the /res/font/ directory. Such as [lacquer_regular.ttf](/samples-java/src/main/res/font/lacquer_regular.ttf).

2. Add a declaration for the font file. You can check the detail in [typeface](/samples-java/src/main/assets/typeface)

3. Use the font in the css file. You can check the detail in [remote_promo.css](/samples-java/src/main/assets/remote_promo.css).

```
// If you want to custom the style of promo message, should pass the local or remote url and the file of typeface declaration
affirmPromotionButton2.configWithHtmlStyling("file:///android_asset/remote_promo.css", typefaceDeclaration);
```

#### HTML rendering of locally styled promos

Affirm can show a locally styled `AffirmPromotionButton` as HTML in a WebView. Affirm turns this on per merchant from the server; no code change is needed.

- The HTML uses the button's text color, size, alignment and font. Only the default, sans-serif, serif and monospace typefaces can switch; a button with any other font, such as one from `res/font`, stays native.
- If the HTML fails before it shows (it isn't ready within 5 seconds, the device has no WebView, or the page fails to load or render), the button shows the native message when Affirm returned usable native text, and is hidden otherwise. If the HTML fails after it shows, the button is hidden.
- Buttons set to HTML with `configWithHtmlStyling` or `app:htmlStyling="true"` always show HTML and are hidden if it fails. Their CSS and font URLs must be `https://` URLs or app files under `file:///android_asset/` or `file:///android_res/`.
- HTML promos keep only basic text, link, image and SVG markup. Scripts, inline styles, and `id`, `name`, `aria-*` and `data-*` attributes are removed, so style by class.
- Line wrapping can differ slightly from native, and the WebView adds some memory and startup time.
- `fetchPromotion` and `fetchHtmlPromotion` are not affected.

To keep locally styled promo buttons native (buttons set to HTML with `configWithHtmlStyling` or `app:htmlStyling="true"` still show HTML):

```java
Affirm.initialize(new Affirm.Configuration.Builder("public key", Affirm.Environment.SANDBOX)
        .setUseLegacyNativeRendering(true)
        .build());
```

To change it after initialization, call `Affirm.setUseLegacyNativeRendering(boolean)`. It applies from the next `configureWithAmount` call.


Tapping on the `AffirmPromotionButton` automatically start prequalification flow.

(Optional) If you want to handle errors, override onActivityResult so that affirm can handle the result.

```java
@Override
protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
    if (Affirm.handlePrequalData(this, requestCode, resultCode, data)) {
        return;
    }
    super.onActivityResult(requestCode, resultCode, data);
}
```

```java
@Override
public void onAffirmPrequalError(String message) {
    Toast.makeText(this, "Prequal Error: " + message, Toast.LENGTH_LONG).show();
}
```

### Fetch promotional message, then display it with your own `TextView`.
- You can get promotional message via `fetchPromotion`, a `SpannableString` object is returned after the request is successful
- `onPromotionClick` This method handle events that click on the promotional message
```java
    TextView promotionTextView = findViewById(R.id.promotionTextView);
    Affirm.PromoRequestData requestData = new Affirm.PromoRequestData.Builder(PRICE, true)
        .setPageType(null)
        .build();

    promoRequest = Affirm.fetchPromotion(requestData, promotionTextView.getTextSize(), this, new PromotionCallbackV2() {
        @Override
        public void onSuccess(@NonNull Promotion promotion) {
            promotionTextView.setContentDescription(promotion.getDescription());
            promotionTextView.setText(promotion.getSpannableString());
            promotionTextView.setOnClickListener(v -> Affirm.onPromotionClick(MainActivity.this, requestData, promotion.isShowPrequal()));
        }
   
        @Override
        public void onFailure(@NonNull AffirmException exception) {
                   Toast.makeText(getBaseContext(), "Failed to get promo message, reason: " + exception.toString(), Toast.LENGTH_SHORT).show();
            }
        });
```

- Call `create` method will initiate the request, and call `cancel` method to cancel the request.
```java
    @Override
    protected void onStart() {
        super.onStart();
        promoRequest.create();
    }

    @Override
    protected void onStop() {
        promoRequest.cancel();
        super.onStop();
    }
```

## Track Order Confirmed
The trackOrderConfirmed event triggers when a customer completes their purchase. SDK provides `AffirmTrack` object to trigger the tracking.

```java
final AffirmTrack affirmTrack = AffirmTrack.builder()
        .setAffirmTrackOrder(affirmTrackOrder)
        .setAffirmTrackProducts(affirmTrackProducts)
        .build();

Affirm.trackOrderConfirmed(MainActivity.this, trackModel());
```

## Fragment supports
We also support using fragment directly, only need to pass a ViewGroup id, we will put the `AffirmFragment` in this specified view.

- Checkout
```java
    // In your activity/fragment, you need to implement Affirm.CheckoutCallbacks
    Affirm.startCheckout(this, R.id.container, checkoutModel(), null, 10, false);

    // - Affirm.CheckoutCallbacks
    @Override
    public void onAffirmCheckoutSuccess(@NonNull String token) {
        Toast.makeText(this, "Checkout token: " + token, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onAffirmCheckoutCancelled() {
        Toast.makeText(this, "Checkout Cancelled", Toast.LENGTH_LONG).show();
    }

    // Required. Not called if you also override the overload below.
    @Override
    public void onAffirmCheckoutError(@Nullable String message) {
        Toast.makeText(this, "Checkout Error: " + message, Toast.LENGTH_LONG).show();
    }

    // Optional.
    @Override
    public void onAffirmCheckoutError(@Nullable String message,
                                      @Nullable AffirmError error) {
        Toast.makeText(this, "Checkout Error: " + message, Toast.LENGTH_LONG).show();
    }
```

- VCN checkout
```java
    // In your activity/fragment, you need to implement Affirm.VcnCheckoutCallbacks
    Affirm.startCheckout(this, R.id.container, checkoutModel(), null, 10, true);

    // - Affirm.VcnCheckoutCallbacks
    @Override
    public void onAffirmVcnCheckoutCancelled() {
        Toast.makeText(this, "Vcn Checkout Cancelled", Toast.LENGTH_LONG).show();
    }

    @Override
    public void onAffirmVcnCheckoutCancelledReason(@NonNull VcnReason vcnReason) {
        Toast.makeText(this, "Vcn Checkout Cancelled: " + vcnReason.toString(), Toast.LENGTH_LONG).show();
    }

    @Override
    public void onAffirmVcnCheckoutError(@Nullable String message) {
        Toast.makeText(this, "Vcn Checkout Error: " + message, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onAffirmVcnCheckoutSuccess(@NonNull CardDetails cardDetails) {
        Toast.makeText(this, "Vcn Checkout Card: " + cardDetails.toString(), Toast.LENGTH_LONG).show();
    }
```

- Promotion
```java
    AffirmPromotionButton affirmPromotionButton = findViewById(R.id.promo);
    Affirm.configureWithAmount(this, R.id.container, affirmPromotionButton, null, PromoPageType.PRODUCT, PRICE, true, null);
```

- Site modal
```java
    // In your activity/fragment, you need to implement Affirm.PrequalCallbacks
    Affirm.showSiteModal(this, R.id.container, null, "5LNMQ33SEUYHLNUC");

    @Override
    public void onAffirmPrequalError(@Nullable String message) {
        Toast.makeText(this, "Prequal Error: " + message, Toast.LENGTH_LONG).show();
    }
```
- Product modal
```java
    // In your activity/fragment, you need to implement Affirm.PrequalCallbacks
    Affirm.showProductModal(this, R.id.container, PRICE, null, PromoPageType.PRODUCT, null)

    @Override
    public void onAffirmPrequalError(@Nullable String message) {
        Toast.makeText(this, "Prequal Error: " + message, Toast.LENGTH_LONG).show();
    }
```

- Since there is no callback, it will return success after 10 seconds timeout
- We will replace using the HTTP API after the API is done

# Example
1. Copy the content of the `gradle.properties.template` to `affirm/gradle.properties`. This step is optional. There is a step inside `affirm/build.gradle` to do this automatically.
2. Run the `samples-java` or `samples-kotlin` within Android Studio.

# Upgrade (from 1.x.x or 2.x.x to 3.0.0)
* If you are using an older version of the SDK, you can refer to this [upgrade document](https://github.com/Affirm/affirm-merchant-sdk-android/blob/master/UPGRADE.md). We recommend that you install the latest version to access the most up-to-date features and experience. 

# Changelog
* All notable changes to this project will be documented in [changelog document](https://github.com/Affirm/affirm-merchant-sdk-android/blob/master/CHANGELOG.md).
