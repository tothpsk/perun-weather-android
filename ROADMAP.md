# Roadmap

Plans after 1.8.0 may change as we test them. We keep app permissions to a minimum.

## Completed in 1.8.0

- Tsunami warnings in Nearby events and in the notification rules.
- Storms nearby: the movement and the arrival of the cell on a lower tile.
- Weather models in the location sources with their grid and forecast length.
- A corrected calculation of the Moon.

## Completed in 1.7.1

- Areas of floods and volcanoes from GDACS on the map.
- GDACS notification rules from the green level.
- LibreWXR alerts in the language of the app.
- Age of radar and satellite frames in the legend of the map.

## Completed in 1.7.0

- GDACS disaster reports in Nearby events.
- Aurora and geomagnetic activity from NOAA SWPC.
- Per-place source settings for aurora and sea data.
- Interactive day and night world map on Sun and Moon.

## Later

### Nearby events on Now

- A row of chips on the Now screen with the counts of nearby events (earthquakes, lightning, fires, disasters) within the area, shown only when a count is not zero; a tap opens Nearby events.
- Off by default, a switch in the Nearby events settings; the counts come from the cache, so Now never waits for the network.
- Open: where on Now it goes (next to or under the alert chip of the main card, or elsewhere).

### Widgets for alerts and nearby events

- Home screen widgets for current alerts and for nearby events (earthquakes, lightning, fires), in the style of the existing widgets.

### Lower minimum Android version

- Lower `minSdk` (now 35, Android 15) so that the app runs on older phones, as a separate step with its own testing.

### Screen size audit

- Check the layouts on narrower, wider and tablet screens, in landscape and in split screen, including the day and night map on Sun and Moon (the map is 6 dp from the interval and 23.5 dp from the bottom; below about 368 dp or above about 409 dp of inner width the gaps change).
