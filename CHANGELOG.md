# Changelog

## [0.15.0.0] - Unreleased

### Fixed

* When an interstitial or rewarded ad fails to show, MAX now receives only the display failure. Before, MAX also received a hidden callback shortly after, so the app could see "hidden" after "failed to display". A failed show does not destroy the ad: it is destroyed when it is dismissed (with no further callback to MAX), or by MAX when it destroys the adapter.
* If an interstitial or rewarded ad is closed before it was displayed, MAX now receives a display failure instead of a hidden callback.

### Changed

* When an interstitial or rewarded ad fails during playback, Velocity Ads SDK 0.15.0 reports the new code 2018. The adapter sends it to MAX as an internal error, as before.

## [0.14.0.0] - 2026-12-14

### Changed

* Wraps Velocity Ads Android SDK 0.14.0.

### Fixed

* Interstitial and rewarded ads are now destroyed when they are dismissed. Before, the adapter only dropped its reference, so the ad was never destroyed.

## [0.13.0.0] - 2026-11-22

### Changed

* Wraps Velocity Ads Android SDK 0.13.0.

## [0.12.0.0] - 2026-11-09

### Changed

* Wraps Velocity Ads Android SDK 0.12.0.

## [0.11.0.0] - 2026-10-04

### Changed

* Wraps Velocity Ads Android SDK 0.11.0.

## [0.10.1.0] - 2026-09-16

### Changed

* Wraps Velocity Ads Android SDK 0.10.1.

## [0.10.0.0] - 2026-09-07

### Added

* Initial release of the Velocity Ads AppLovin MAX custom-network adapter for Android.
* Wraps Velocity Ads Android SDK 0.10.0.
* Supports AppLovin MAX SDK 13.x.
* Requires Android API 24 or later.
* Supported ad formats: Interstitial, Rewarded, and Banner / MREC.
* Reads the Velocity app key from the **App ID** field of the MAX dashboard ad-unit entry.
* Forwards GDPR user consent and CCPA Do Not Sell signals from AppLovin to the Velocity SDK.
