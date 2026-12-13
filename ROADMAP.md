# Roadmap

Plans for Perun Weather for Android after 1.6.0. Nothing here is a promise or has a date; items move as they are tried and tested. Every change keeps the rule of as few app permissions as possible.

## 1.6.1 – fixes

- Bug fixes and small adjustments reported after 1.6.0.

## Later

### Nearby events on Now

- A row of chips on the Now screen with the counts of nearby events (earthquakes, lightning, fires, disasters) within the area, shown only when a count is not zero; a tap opens Nearby events.
- Off by default, a switch in the Nearby events settings; the counts come from the cache, so Now never waits for the network.
- Open: where on Now it goes (next to or under the alert chip of the main card, or elsewhere).

### Widgets for alerts and nearby events

- Home screen widgets for current alerts and for nearby events (earthquakes, lightning, fires), in the style of the existing widgets.

### Lower minimum Android version

- Lower `minSdk` (now 35, Android 15) so that the app runs on older phones, as a separate step with its own testing.

### GDACS – volcanoes, floods, tsunami

- [GDACS](https://www.gdacs.org/) (Global Disaster Alert and Coordination System of the United Nations and the European Commission), no API key: floods, tropical cyclones, volcanoes, droughts, wildfires and earthquakes with green, orange or red alert levels; earthquake events can carry tsunami information ([API](https://www.gdacs.org/gdacsapi/swagger/index.html)).
- Most useful for volcanoes and larger floods, and tsunami for coastal places, as another type in Nearby events.

### Aurora and geomagnetic storms

- [NOAA Space Weather Prediction Center](https://www.swpc.noaa.gov/) data, no API key: the 30–90 minute aurora forecast (OVATION) and the planetary Kp index with its forecast ([data](https://services.swpc.noaa.gov/json/)).
- During strong geomagnetic storms the aurora can be seen over Central Europe too.
