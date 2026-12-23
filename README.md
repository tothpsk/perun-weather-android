# Perun Weather for Android

*Weather, made visible.*

Perun Weather is a weather app for Android built around charts. Instead of an icon and a handful of numbers, it shows how the forecast develops over time, so you can read the data yourself and judge what it means. It covers forecasts, weather alerts, nearby events, aurora forecasts, air quality and pollen, sea data and weather maps. There are no ads and no account.

It is the Android version of [Perun Weather for Linux and Windows](https://github.com/tothpsk/perun-weather), written in Kotlin with Jetpack Compose.

[**Download the latest release**](https://github.com/tothpsk/perun-weather-android/releases/latest) | [Changelog](CHANGELOG.md) | **Requires:** Android 15 (API 35) or newer | **Languages:** Slovak, British English

## A tour of the app

### Now

The current conditions for the selected location: temperature and what it feels like, the most serious active alert, a summary of the day and a grid of tiles for precipitation, wind, cloud cover, UV, humidity, air pressure, fire danger, aurora and more. You choose which tiles are shown and in what order. When rain is expected within the next hour, a precipitation nowcast appears, and when there are storm cells or lightning nearby, a storms card shows their distance and direction.

Swipe left or right to move between your saved locations. Every location can have its own weather model and alert sources. You can also choose aurora and sea data sources separately for each place. The list of saved locations marks every place that has an official alert.

A long press on the feels-like temperature opens a colour scale with its bands, from freezing to hot.

A long press on the app icon offers shortcuts to Now, Forecast, Maps and Alerts.

<p align="center">
  <img src="docs/screenshots/now.png" alt="Current conditions, daily summary and weather tiles" width="260">
  <img src="docs/screenshots/nowcast.png" alt="Precipitation nowcast and storms nearby" width="260">
</p>

### Forecast

The forecast lists the coming days for one parameter at a time. The bar at the top switches between temperature, precipitation, wind, cloud cover, UV, humidity, visibility and others, and you can also swipe between them. Opening a day shows its hourly detail, with one row for every parameter and a cursor you can drag to read the values at a given time. Precipitation is drawn as bars, and a swipe over the name of the day opens the next or the previous day. At the cursor, precipitation is shown as snow depth for snow, as an amount for rain, and as both for rain with snow. The daily cloud cover is the median of the hours between sunrise and sunset.

<p align="center">
  <img src="docs/screenshots/forecast-days.png" alt="Forecast by day for temperature" width="260">
  <img src="docs/screenshots/forecast-day.png" alt="Hourly detail of one forecast day" width="260">
</p>

### Charts and uncertainty

The charts show several days at once. With the uncertainty band switched on, each curve shows the median of an ensemble forecast (P50) together with its range (percentiles P10 to P90 by default), so you can see how sure the forecast is, not only what it says. The touch cursor shows the values at the chosen time and the alerts active at that moment. The precipitation probability is the forecast of the model, without a band. When the selected weather model lacks a value, the app fills it in from the Best match model and says so.

<p align="center">
  <img src="docs/screenshots/charts.png" alt="Temperature and precipitation charts with an uncertainty band" width="260">
</p>

### Alerts

Active alerts are drawn on a timeline with one row for each kind of hazard, marked by its icon and coloured by its level; a warning of two hazards, such as freezing rain and blowing snow, shows both icons. The alerts overview under the chart lists them in short cards. A tap on a bar or a card opens the details of the warning: its validity, description, advice and area, the issuer with a link to the warning, and its sources. A warning sent in more languages can be switched between them; it opens in the language of the app when the issuer sends one, otherwise in English. The app does not translate the texts.

Four sources can be combined freely:

- Local alerts computed in the app from the forecast, shown apart from the official ones.
- MeteoAlarm for Europe. A place gets the alerts of the warning areas it lies in, by its position.
- LibreWXR for the world.
- FOSS Public Alert Server for the world (meteorological alerts only).

The same official warning from more sources is shown once, with all its sources: warnings are joined by the identifier of their CAP message. An updated or cancelled warning replaces its older version. A new installation turns on all four sources.

Under the alerts, a fire danger panel shows the EFFIS forecast of the Fire Weather Index for today and the next five days, as one row of the same timeline, each day in the colour of its danger class. A tap on a day opens its details: the class, the Fire Weather Index and its five sub-indices, each with a short explanation. It is a model forecast, not an official warning. The Fire danger tile on Now shows today's value and opens this panel.

<p align="center">
  <img src="docs/screenshots/alerts.png" alt="Alert timeline, the alerts overview and the fire danger forecast" width="260">
</p>

### Nearby events

The second tab of Alerts shows recorded earthquakes, satellite detections of lightning and active fires, and disaster reports from GDACS. Use the four filters below the map to choose which events appear on the map and in the list.

The OpenStreetMap view marks the chosen area with a dashed circle. Earthquake colours indicate magnitude, while lightning bolts and flames are coloured by age. A legend explains the colours, and the World view shows strong earthquakes worldwide. Nearby strikes are grouped into storms and nearby fire detections into fires. The affected area of a flood and the circle of a volcano from GDACS are drawn when the report is opened.

Each card shows the distance and direction from the location. Tap it for details, such as the magnitude, depth and region of an earthquake or the number of detections of a fire. Set the area, periods and minimum magnitude in Settings.

<p align="center">
  <img src="docs/screenshots/events.png" alt="Nearby events on the map and in the event list" width="260">
  <img src="docs/screenshots/disasters.png" alt="GDACS disaster report in Nearby events" width="260">
</p>

### Aurora

The aurora forecast shows how geomagnetic activity changes over time. Open it from the Aurora tile on Now to explore the forecast from the NOAA Space Weather Prediction Center.

<p align="center">
  <img src="docs/screenshots/aurora.png" alt="Aurora forecast and geomagnetic activity" width="260">
</p>

### Air quality and pollen

The air quality index on the European or the US scale, particulate matter, gases and pollen, with the same two views as the forecast: the coming days for one parameter, and the hourly detail of a day. A swipe over the header of the hourly detail opens the next or the previous day.

<p align="center">
  <img src="docs/screenshots/air-quality.png" alt="Air quality index by day" width="260">
  <img src="docs/screenshots/air-quality-day.png" alt="Hourly detail of air quality for one day" width="260">
</p>

<p align="center">
  <img src="docs/screenshots/pollen.png" alt="Pollen by day" width="260">
  <img src="docs/screenshots/pollen-day.png" alt="Hourly detail of pollen for one day" width="260">
</p>

### Sea data

For places by the sea, charts of sea temperature, sea level and other marine data. The sea level chart marks the model maximum and minimum, and a tap on the legend hides or shows the markers. The section can be switched off when you do not need it.

<p align="center">
  <img src="docs/screenshots/marine.png" alt="Sea temperature and sea level charts" width="260">
</p>

### Maps

A weather map with radar, including its short-term forecast, and other LibreWXR layers, with animation and a time slider. The legend shows how old the latest radar and satellite frames are. Maps supplement the forecast and official warnings; they do not replace them.

<p align="center">
  <img src="docs/screenshots/maps.png" alt="Weather map with radar and a time slider" width="260">
</p>

### Sun and Moon

Sunrise and sunset, the length of the day and its change, moonrise and moonset, the time the Moon is above the horizon and the phase of the Moon. A tap on a row explains its value in words.

Switch from the chart to the world map to see where it is day or night. The map marks the Sun, the Moon and your selected location. Drag to move through time or use the date arrows to step by 15 minutes, 1 hour, 1 day or 7 days. Tap Now to return to the present.

<p align="center">
  <img src="docs/screenshots/sun-moon.png" alt="Sun and Moon chart for the selected day" width="260">
  <img src="docs/screenshots/day-night-map.png" alt="World map showing daylight, darkness, the Sun, the Moon and the selected location" width="260">
</p>

### Notifications

- Current conditions as a permanent notification, and a chosen value in the status bar.
- Weather alerts from a chosen severity, for the active location, all locations or a chosen set. The alerts of each place are grouped under its name, and a tap opens the details of the warning. The same warning from more sources is announced once, and an update only when its level rises.
- Optionally, a persistent alert notification for each place while it has warnings, with one line for each warning.
- Your own rules for a parameter and a threshold, for one or several locations. A rule notification stands in the group of its place below the warnings, and it goes away when the forecast no longer fulfils the rule.
- Summaries of today and tomorrow at a chosen hour.
- Nearby events: an earthquake from a chosen magnitude within a chosen distance, lightning within a chosen distance, and a fire detected within a chosen distance, each new event announced once.
- Fire danger: when the forecast for today or tomorrow reaches high, very high or extreme, at most once a day per place.

### Widgets

Ten home-screen widgets are available, each with its own settings, which open from the home screen and from the Settings of the app:

- Compact: the current weather in one row.
- Next 6 hours: the current conditions and the coming hours.
- Meteogram: a chart of the coming days, with precipitation bars coloured by kind. A tap opens Now for the place of the widget.
- Day by hours: the hours of one day as a chart. Arrows switch the day and a tap opens that day in Forecast.
- 6 days: the forecast by day.
- Air and pollen: the air quality index or the pollen, with pollutants or kinds of pollen at larger sizes.
- Sun and Moon: the Sun or the Moon, with more values at larger sizes.
- Compact with clock: the time and the date, the current weather, the place and one chosen value. A tap on the time opens the clock app, on the date the calendar.
- 6 days with clock and 6 hours with clock: the time and the date, the current weather and the coming days or hours, with an optional bottom row from three rows of height.
- Precipitation and storms: rain for the next two hours, storm cells and lightning nearby on a radar circle, and the nearest storm.

The wind direction is an arrow that points to where the wind blows to: behind the wind speed in Compact, Next 6 hours and 6 days, and as a row above the chart in Meteogram. The pressure icon shows the trend of the pressure.

A widget that shows a place also shows the strongest official warning of the period it covers: the next 24 hours, the hours of its chart, the six days or the shown day. Local estimates stay in the app.

The widgets are new; their look and behaviour may still change.

### Settings

Background refresh with battery and network rules, language, units and the air quality scale, the choice of tiles, chart and forecast options, notifications, widgets, and backup and restore of the whole configuration.

<p align="center">
  <img src="docs/screenshots/settings.png" alt="Settings" width="260">
</p>

## Why another weather app

There are plenty of great weather apps for Android, so why make a new one? I had two reasons.

The first is that every app I tried was missing something I wanted, or it was full of ads.

The second is my family. They prefer mobile devices, and for them to be able to try Perun Weather at all, I had to bring it to Android. I did it with the help of vibe coding, using AI models from the Claude family.

This is a hobby project. I use and test it myself, but it may contain errors.

## About the name

Perun is the highest god of the early Medieval Slavic pantheon, the lord of the sky, thunder, lightning and storms. He was also associated with rain, fertility and the oak, and his symbols included fire, wind, mountains, the eagle and the thunder axe.

The name seemed fitting for an application that follows storms, rain and wind through the data. It refers only to the mythological figure and has no political or religious meaning.

*Source: [Perun on Wikipedia](https://en.wikipedia.org/wiki/Perun).*

## Perun Weather on the desktop

The original [Perun Weather](https://github.com/tothpsk/perun-weather) is a desktop application for Linux (Fedora and Debian packages) and Windows. The Android app follows its design and requirements, adapted to a phone.

## Install

1. Download `Perun-<version>.apk` from the [latest release](https://github.com/tothpsk/perun-weather-android/releases/latest). The release also contains a `.sha256` file for checking the download.
2. Open the APK on the phone and allow installation from that source when Android asks.
3. To update, install the newer APK over the existing app. Your locations and settings are kept.

There is no preset location: on the first start the app asks you to add one, by search or from your current position.

The app is not on Google Play and does not update itself.

## Data sources

Perun Weather does not produce meteorological data. It fetches and visualises data from these services:

- [Open-Meteo](https://open-meteo.com/) (CC BY 4.0) for current weather, forecast, air quality and pollen (CAMS/Copernicus) and sea data.
- [LibreWXR](https://librewxr.net/) for the precipitation nowcast, storm cells, lightning, map layers and alerts.
- [MeteoAlarm](https://meteoalarm.org/) and the KDE [FOSS Public Alert Server](https://alerts.kde.org/) for alerts.
- [EMSC](https://www.emsc-csem.org/) and [USGS](https://earthquake.usgs.gov/) for earthquakes.
- [GDACS](https://www.gdacs.org/) for disaster reports in Nearby events.
- [NOAA Space Weather Prediction Center](https://www.swpc.noaa.gov/) for aurora forecasts and geomagnetic activity.
- Day and night map: made with [Natural Earth](https://www.naturalearthdata.com/) (public domain land data).
- [LibreWXR](https://librewxr.net/) for lightning detected by satellite (EUMETSAT MTG Lightning Imager over Europe and Africa, NOAA GOES GLM over the Americas).
- [Copernicus EMS – EFFIS/GWIS](https://forest-fire.emergency.copernicus.eu/) (CC BY 4.0) for the fire danger forecast and active fires, detected by [NASA FIRMS](https://firms.modaps.eosdis.nasa.gov/) (VIIRS, MODIS) and Copernicus Sentinel-3.
- [Nominatim](https://nominatim.openstreetmap.org/) (OpenStreetMap) for the names of places near earthquakes, storms and fires.

The full list with links is in the app under About, Data sources. Forecasts are model output and may contain errors; do not rely on the app as the only source for safety-critical decisions, and consult official warnings. To get the data, the app sends the coordinates of your saved locations to these services.

## Building

GitHub Actions builds the debug APK, runs unit tests and Android lint. The workflows use JDK 17, Gradle 8.9, Android SDK platform 35 and Build Tools 35.0.0. For a local build with these installed and the SDK configured:

```sh
gradle :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The debug APK is the app `sk.perun.weather.debug`, named Perun Debug, so it installs next to the released app. It is signed with the fixed debug key in `app/perun-debug.p12` (password `android`), so every debug build, local or from GitHub Actions, installs over the previous one. This key is for test builds only; releases are signed with the release key in the Release workflow.

## Feedback

Bug reports and ideas are welcome in [Issues](../../issues). This is a hobby project, so replies may take a while.

## License

MIT, see [LICENSE](LICENSE). Data from third-party providers remains under the terms of those providers.
