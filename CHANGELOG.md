# Changelog

## [0.14.0.0] - 2026-12-13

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
