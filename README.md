# TourShake

TourShake is an Android application that suggests nearby tourist attractions when the user shakes their phone.

The application uses the device location, Google Maps and Google Places to find tourist attractions within a configurable search radius.

## Screenshots

<p align="center">
  <img src="docs/screenshots/main-screen.jpg" width="260" alt="TourShake main screen">
  <img src="docs/screenshots/main-screen2.jpg" width="260" alt="TourShake main screen">
  <img src="docs/screenshots/place-details.jpg" width="260" alt="TourShake place details">
  <img src="docs/screenshots/navigation.jpg" width="260" alt="TourShake navigation">
</p>

## Features

- Displays the user's position on Google Maps.
- Searches for nearby tourist attractions.
- Detects a shake gesture using the phone accelerometer.
- Provides a configurable search radius.
- Displays photographs and information about the selected place.
- Opens Google Maps navigation to the destination.

## Requirements

- Android Studio
- Android device or emulator
- Google Cloud project
- Google Maps API key

## Google Maps configuration

The project requires your own Google Maps API key.

Enable the following APIs in Google Cloud:

- Maps SDK for Android
- Places API

Open the `local.properties` file in the root directory and add:

```properties
MAPS_API_KEY=YOUR_GOOGLE_MAPS_API_KEY
```


The `local.properties` file is excluded from Git. Each developer must configure their own API key.

## Usage

1. Select the desired search radius.
2. Shake the phone.
3. TourShake selects a nearby tourist place.
4. Press **View information** to read its description.
5. Press **Start route** to open navigation in Google Maps.

## Planned improvements
- AI-generated tourist descriptions
