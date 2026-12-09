# Website App Builder — starter
Upload all files (including .github) to a new GitHub repository. In Settings > Pages choose Deploy from a branch, main, /docs. In Actions choose Generate Android app > Run workflow, enter HTTPS URL, app name, unique package ID, version and version code. Download android-build artifact after success and extract the APK. The Pages UI copies settings and opens the workflow; it does not dispatch builds automatically. No token is exposed. Use the Actions UI directly if Pages is unavailable. Debug APK is for testing only; release AAB is unsigned. Debug signing keys on ephemeral runners may differ between builds. Production signing, stable keys, icon/splash customization, pull-to-refresh, Firebase, file upload, payment and Shopify checkout testing, AdMob and iOS are not implemented. HTTPS pages have JavaScript enabled but no native JS bridge. Do not publish without testing and reviewing Play requirements. This template has not been compiled in the authoring environment. GitHub Actions usage limits apply.

## performance-v2

Pushes to this branch build a debug-signed APK for `https://gaadivista.com/` with package
`com.gaadivista.performance`. The workflow also builds an unsigned AAB and runs Android lint.
Download `android-build` from the run's Artifacts section. To build for another site, select
`performance-v2` in **Run workflow** and supply a different HTTPS URL and package ID.
The optional **Allow third-party cookies for embedded checkout** switch is off by default.
Enable it for builds whose embedded checkout requires cross-site cookies.

The app loads the configured URL directly into one hardware-accelerated WebView. It uses
Chromium's default HTTP cache policy and preserves JavaScript, DOM storage, first-party
cookies, and HTTPS redirects for storefront and checkout flows. Cross-site cookie and
external-app behavior can differ across storefronts. Android 6 does not expose gesture
information in the legacy routing callback, so external app links are blocked there.
On a renderer crash the app offers to open the home page without replaying the checkout.

### Compare on a device

Install the branch APK and the WebToNative APK on the same phone. Use the same Android
System WebView version, storefront, connection, and display settings. Run each scenario
at least five times for each APK and compare medians and ranges.

| Scenario | Measurement |
| --- | --- |
| Cold process, warm cache | Force-stop each app, then record launch to visible storefront |
| Fresh install or cleared data | Record launch to visible storefront and product page load |
| Repeat navigation | Open the same home, collection, and product pages again |
| Scrolling | Use the same product, distance, and gesture speed. Compare frame timing |
| Memory | Compare app PSS with `adb shell dumpsys meminfo PACKAGE` after a fixed browsing sequence |
| Shopify and Releasit COD | Select variants, add to cart, open the COD form, test validation, and use a test order only on an authorized test storefront |

Use screen recording for visible timing across both APKs. For branch diagnostics, run
`adb logcat -s WebsitePerformance:I`. The debug APK logs activity-to-first-commit,
main-frame load times, failures, and renderer exits locally. On API 24+, backgrounding
the app logs the count of delivered window frame reports near scrolling, over-budget
reports, the maximum duration, and listener drops. Commit means the old page is no
longer drawn. It does not measure first contentful paint. Window frames provide an
estimate of scroll smoothness and do not account for all Chromium compositor frames.
No URLs or checkout data are logged by this instrumentation.
