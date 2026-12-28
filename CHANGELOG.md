# Changelog

All notable changes to Perun Weather for Android. The format follows [Keep a Changelog](https://keepachangelog.com/) and versions follow semantic versioning.

## [Unreleased]

## [1.8.0] - 2026-12-28

### Added

- Location sources: the weather model list shows the grid and the forecast length of every model. Regional models that have data for the place come first, then the global models, and Best match has a short note.
- Location sources: the NCEP RRFS models and the GeoSphere C-LAEF are in the list of models.

### Changed

- Location sources: MeteoSwiss ICON CH2 is described with its 2.1 km grid, and the seamless model with the forecast lengths of CH1 and CH2.
- Sun and Moon: one corrected calculation of the Moon for the screen, the Now tile and the map. The phases were up to 5 hours off, the illumination 1 to 2 percentage points and the moonrise up to 15 minutes. Moonrise and moonset allow for parallax and refraction.
- Storms nearby: a shorter left side - the distance with the direction, the movement as an arrow with the speed in the wind unit, the arrival as a highlighted label and the lightning count with a bolt.
- Storms nearby: the arrival counts from the edge of the cell (its radius from the area of LibreWXR), not from its centre.
- Storms nearby: the radar shows where the main cell will be in 15, 30 and 45 minutes, and draws the main cell by its area.
- Storms nearby: a lower tile with a smaller radar, a bolt as large as on the radar, a bolder movement arrow and the distance as "km to S"; the help explains the lightning count (the last 30 minutes, within 25 km).
- Storms nearby: the radar sits below the title with the scale inside it; with lightning within 25 km but no storm cell the tile says that a storm is near you, and the help explains that cells need a radar.
- Nearby events: tsunami warnings of LibreWXR are among the disasters (card, bubble, detail, the outline of the area on the map); the Cunami type of Settings > Nearby events follows with the notifications.
- Warnings: a tsunami warning of LibreWXR is shown although its message is geophysical, not meteorological; other geophysical alerts, earthquakes among them, stay out.
- Nearby events, GDACS: Zoom in on the map and a tap on a card fly closer to a volcano and a flood; a tropical cyclone keeps the wide view of its track.
- Notifications, Nearby events: a rule that is added or changed is checked at once, so an event that already fulfils it is announced without waiting for the next background refresh.

### Fixed

- Now: stale data are no longer loaded again and again.
- Background refresh: a refresh that fails is tried again.
- Settings, backup: the GDACS events that were already announced are no longer exported.
- Sun and Moon widget: at sunrise and sunset the Sun comes up from behind the horizon, as on the tile of Now, instead of showing its lower half under it.

## [1.7.1] - 2026-12-23

### Added

- Nearby events, GDACS: the affected area of a flood and the circle of a volcano are drawn on the map when the detail of the event is opened. The detail of a volcano says that its circle is indicative, not a modelled impact zone.
- Nearby events: a tap on the bubble of an event on the map scrolls to its detail in the list, also for an event outside the area.
- Notifications, Nearby events: the GDACS rule can start at the green level; a new rule stays at orange.
- Maps: the legend shows how old the latest radar and satellite frames are.

### Changed

- Alerts: LibreWXR alerts are requested in the language of the app. The text of an alert keeps the language that the server returned, and the note of the source says so.
- Nearby events, GDACS: the detail of an event is refreshed when it is opened, unless it was loaded less than 10 minutes ago. The note about the position of a flood goes away once its area is shown.
- Alerts: when network fails, active warnings loaded in the last 24 hours remain visible until their expiry time instead of disappearing completely.
- Now: a tap on the temperature or on the feels-like temperature opens the Forecast screen with the temperature parameter active.
- Day by hours widget: it shows how old its data are (from 3 hours), tries again every 15 minutes while the data are old, and hides data older than 48 hours.
- Now: when the data shown are older than 2 hours (the network is down and the last load is used), a note says how old they are.
- Now: the screen shows the last loaded data at once when it is opened again, and the Aurora and Fire danger tiles keep their last value when a refresh fails, so they no longer drop to "no data" after a short outage.
- Offline: one retention policy for all cached data. The forecast, aurora and GDACS can be shown up to 48 hours after the last successful load when the network fails, earthquakes, fires and fire danger up to 24 hours (before 6 hours, and none for earthquakes, fires and fire danger). Alert feeds are still never shown stale. The cache is kept for 7 days and limited to 60 MB.

## [1.7.0] - 2026-12-18

### Added

- Nearby events: view disaster reports from GDACS on the map and in the event list.
- Aurora: explore geomagnetic activity using NOAA Space Weather Prediction Center data.
- Location settings: choose aurora and sea data sources separately for each place.
- Sun and Moon: explore daylight and darkness on a world map with the Sun, Moon and selected location. Drag to move through time or step by 15 minutes, 1 hour, 1 day or 7 days. Tap Now to return to the present. Map data: Natural Earth.

### Changed

- Nearby events: updated map popups and enlarged the disaster icon.

### Fixed

- Nearby events: fixed unintended refocusing when zooming the map.

## [1.6.2] - 2026-12-10

### Fixed

- Long forecast, precipitation: when it snows, the value at the cursor also shows the snow, as the hourly chart of the Forecast screen does: "1.6 mm · snow 1.2 cm" (water equivalent of all precipitation, then the depth of fresh snow). The short (i) tip names the bar colours (blue rain, white snow, purple mixed) and the help explains the snow part.
- Alerts, Nearby events: the gap between the Events overview title and the first card is the same as under Alerts overview on the Alerts tab again; the sort summary and the direction icon keep their large touch areas.

## [1.6.1] - 2026-12-06

### Added

- Alerts, Nearby events: the Events overview can be sorted. At the right end of its title a short grey summary of the order (for example "Nearest · by type") opens a small menu: Newest (as before, the default), Nearest (a storm and a fire by their nearest strike or detection), Strength (magnitude, number of strikes, number of detections, largest first) and A–Z (by place name in the language of the app; storms and fires whose place is not known yet go last), and Group by type, which shows earthquakes, storms and fires one after another, each under a small heading with its icon and count, only the selected types and none that are empty. Strength compares only within a type, so it groups by itself and the switch stays on until another order is chosen. Next to the summary, a sort icon turns the order around with each tap (oldest, farthest or weakest first, Z to A); its arrow points up for ascending and down for descending. Ties stay newest first and events without a value (an earthquake without a magnitude, a place not known yet) stay last in both directions. The order, its direction and the grouping are remembered and included in the settings backup; an event opened from a notification or the map outside the area stays at the top.

### Fixed

- Alerts, Nearby events: the opened fire no longer ends with a line of licence credits ("© European Union, Copernicus EMS – EFFIS/GWIS", Copernicus Sentinel, NASA FIRMS). The credits are in the (i) under the list and in the More sheet, which now also lists the Copernicus Sentinel credit and NASA FIRMS (LANCE) with its acknowledgement and disclaimer next to EFFIS.
- Settings, backup: the exported settings no longer contain what the notifications already announced (warnings, earthquakes, fires, storms, the fire danger day and whether a rule currently holds). Restored on another phone this used to keep those notifications quiet. Replace in the import now deletes only the settings and keeps this bookkeeping of the phone, so nothing is announced twice, and the preview counts only the settings that are restored.
- Android backup and transfer to a new phone leave out the same caches and state as the in-app backup: the place names of nearby events, the warnings kept for the widgets, the model availability, the last position of Current location and a pending widget restore.

## [1.6.0] - 2026-12-06

### Added

- Alerts: the screen has two tabs, Alerts (as before) and Nearby events. Nearby events shows recorded earthquakes on a map (OpenStreetMap, as on the Maps screen) with the location, a dashed circle of the chosen radius, the earthquakes inside it as round markers in the magnitude colour with a small seismogram inside, about as high as a lightning bolt and only slightly bigger for stronger ones, and the other loaded ones grey and faded (Europe and, worldwide, M 4.5 and more from the last 7 days); round buttons return to the location, show the whole world, reload earthquakes and lightning (the arrow spins while they load) and open a legend of the map: the earthquake marker with the magnitude colours (under 2, 2–3, 3–4, 4–5, 5–6, 6 and more), the lightning bolt with its age colours, the dashed circle of the chosen area, the location pin and grey for outside the area. The scale bar and a short one-line credit "Leaflet | © OpenStreetMap contributors" sit side by side in the bottom corners as on the Maps screen; the data sources are credited in the source line under the list. A tap on any marker shows a small dark bubble with the place and, in grey, the country on one line, then the magnitude in its colour, a dot and the date and time ("M 4,6 · 1. 12. 10:27"); a tap on the bubble or a long press on the dot opens the full detail in the list (for an earthquake outside the radius at the top of the list until it is closed). The map and its tiles appear as soon as the page loads, the map fills its box inside the scrolling tab, and if something fails, the map says what. Under the map, titled Events overview like Alerts overview on the first tab, the list shows the earthquakes within the radius. Each card has the earthquake mark, the name of the nearest town or village, one line with the distance and direction, the country and how long ago, and the magnitude on the right in its colour. The magnitude shows as a number, or "M 4,6" in the bubble and the detail, without the method: ML, mb, Ms, Mw and others are measured differently and cannot be converted into each other. A tap on a card opens its detail in place, in a container in the magnitude colour: the place and a magnitude pill (a tap closes it), the class of the earthquake, then two columns, each item a small icon with its label and the value under it, Position, Region and Time on the left and Distance, Depth and Magnitude on the right (with the method and a short name, for example "4,6 (mb, body-wave)") (felt reports and the tsunami flag too when USGS gives them), the buttons Zoom in on the map and EMSC or USGS (the event page), the publisher, the sources and the time of the update. The data come from EMSC in Europe and from USGS elsewhere and for the world; tapping a source name opens its website, and the (i) next to it says that these are recorded earthquakes, not a forecast or an early warning. Place names come from OpenStreetMap Nominatim in the language of the app, only for the cards on the screen, one at a time and at most one request a second, and are kept on the phone; until then, or at sea, the card shows the place named by EMSC or USGS. Titles of the cards, the details and the bubbles show only the place; the country is in the second line (for USGS "5 km SW of Bagadó, Colombia" the title is Bagadó). The badge on the bottom bar still counts only the official warnings.
- Alerts, Nearby events: lightning. Strikes detected by satellite (LibreWXR: EUMETSAT MTG LI over Europe and Africa, NOAA GOES GLM over the Americas) from the chosen period within the area are grouped into storms: strikes less than 15 km from each other belong to one storm. Under the map, three pills with only an icon and a count (earthquakes, lightning, fires) choose what the map, the list and the number on the tab show; any combination works, one always stays on, the choice is kept, a screen reader says the full name with the count. The map draws each strike as a small lightning bolt, the same shape as in the pill, above the earthquake dots, coloured by age (red under 15 minutes, yellow 15 to 30 minutes, grey older) with a thin dark solid outline, and also shows strikes further away. A tap on a bolt shows the same dark bubble as for earthquakes, with the place and the country on one line and the time of that strike under it; a tap on the bubble or a long press opens the storm's detail in the list. Earthquakes and storms share one list, newest first: a storm card has a bolt in its age colour, the nearest town or village, the distance and direction of the nearest strike, the country and the time since the last strike, and the number of strikes on the right. The opened storm uses the same layout as an earthquake: the number of strikes, when the last one was, then position, region and strikes in the period on the left and the distance of the nearest strike, the first and the last strike on the right, Zoom in on the map, LibreWXR as the publisher, the satellites as sources and the time of the update. Lightning refreshes when the tab opens and every 2 minutes while it is on the screen. The source line under the list names only the sources of the chosen types, and its (i) explains the colours, says that satellite positions are approximate (a few km), the data may be a few minutes up to about half an hour behind (Meteosat sends strikes in batches) and include lightning within clouds, and that this is not an early warning. When Meteosat strikes are shown, the storm detail (under the sources) and the (i) text carry the attribution "Contains modified EUMETSAT Meteosat data" with the year, as the data licence (CC BY 4.0) requires.
- Alerts, Nearby events: fires. Active fires detected by satellite (Copernicus EMS – EFFIS/GWIS, from NASA FIRMS VIIRS and MODIS and Copernicus Sentinel-3) from the last 1, 3 or 7 days within the area. The fires pill shows how many fires there are. Detections less than about 3 km apart (5 km with MODIS, which is coarser) are one fire. The map draws each detection as a small flame, the same size as the lightning bolt, coloured by age: deep orange under 6 hours, amber 6 to 24 hours, grey older. The map legend lists the flame and these colours. A tap on a flame shows the dark bubble with the place and the country and the flame in its age colour with "požiar" and the time of the detection; a tap on the bubble or a long press opens the fire in the list. A fire card has a flame in its age colour, the nearest town or village, the distance and direction of the nearest detection, the country, the time since the last detection and the number of detections on the right. The opened fire says when the last detection was, then position, region and detections (with the strongest fire radiative power, "6 (najvyššia 12,4 MW)") on the left and distance, first and last detection on the right, Zoom in on the map, EFFIS/GWIS as the publisher, the satellites as sources and the time of the update. Fires refresh when the tab opens, every 30 minutes while it is on the screen and with the refresh button. The (i) under the list says that satellite detections are about 3 hours behind, may miss fires under clouds and include other hot spots (such as industry), and carries the EFFIS (CC BY 4.0), Copernicus Sentinel and NASA FIRMS credits with the LANCE disclaimer. When there are more detections than the app loads (5,000), the newest are shown and a note says so.
- Alerts: fire danger. Under Alerts overview (also when there are no alerts) a panel "Požiarne nebezpečenstvo – model" ("Fire danger – model forecast" in English), in the same dark bordered panel as Alerts overview, shows the EFFIS fire danger forecast for the place for today and the next 5 days. It is one row like a row of the alerts chart: a flame on the left and, on the same dark track, a rounded bar for each of the six days, the bars touching each other, each in the official EFFIS class colour of its Fire Weather Index, with the same day names under it and the white "now" marker. As in the alerts chart, holding and dragging a finger over the row shows the blue cursor with its time and the class of the day under it. A tap on a day outlines its bar in blue as a chosen alert and opens its detail under the row, inside the panel, laid out like an opened alert: the flame, "Požiarne nebezpečenstvo" and the class in a level pill at the right; Validity, that day from 0:00 to 24:00 with the same progress bar as alerts; Details, the FWI and the indices ISI, BUI, FFMC, DMC and DC, each with its value in a pill in the colour of its own EFFIS class, the class name and a one-line explanation (for example FFMC: moisture of fine surface fuels – how easily a fire ignites); then the issuer Copernicus EMS – EFFIS (a link), the sources EFFIS and ECMWF and the time of the update. A tap on the header closes it, a tap on another day switches to it. The (i) in the title says that this is a model forecast and not an official warning (those appear in the alert list), explains all six indices, says that higher means drier and more dangerous and that it is an ECMWF model forecast (about 8 km) from the Canadian FWI system used by EFFIS. If the forecast cannot be loaded, the panel says so. The footer of the screen names EFFIS with a link to its licence, and the More sheet lists it with the full credit.
- Now: a new tile Fire danger ("Riziko požiaru" in Slovak, also in the tile list in Settings) laid out like the other tiles: today's Fire Weather Index as the value with FWI as its unit ("0,4 FWI"), the class name under it in the class colour, and on the right a flame outline filled with the class colour, like the humidity drop. The darkest classes are too dark to read on the tile, so their name is shown in a lighter shade of the same colour. It is shown by default, also for users who chose their tiles before, and can be hidden and moved like the other tiles in Settings. A tap opens Alerts with the fire danger panel scrolled into view and today open. While the tile is shown, the footer of Now names EFFIS.
- Settings, Nearby events: a Fires part with the period (1, 3 or 7 days, 3 by default) and "Hide low-confidence detections" (on by default).
- Notifications, Nearby events: one more rule. Fire notifies about a fire detected within 10, 25, 50 or 100 km ("Požiar 28 km SV · Senec · 13:12"; expanded the number of detections, the strongest radiative power and that satellite detections are about 3 hours behind). Each fire notifies once; new detections of the same fire update its notification silently, and it sounds again only when satellites detect it at least 12 hours after its last sound. It uses the Nearby events channel and group and is checked in the usual background refresh.
- Notifications, Phenomena: a Fire danger rule. It notifies when the EFFIS forecast for today or tomorrow reaches high, very high or extreme ("Požiarne nebezpečenstvo zajtra: veľmi vysoké · Petržalka"), at most once a day per place and rule and not before 7:00, with the other notifications of the place. A tap opens Alerts with the fire danger section on that day. A fire danger rule made in an earlier test build moves to this group by itself and keeps its settings.
- Alerts: the screen remembers its tab. After a change of location, a visit to another screen or a restart it opens on the tab used last, and a tap on Alerts in the bottom bar while the screen is open switches between Alerts and Nearby events. A notification or a tap on Now opens the tab it is about without changing the remembered one; that tab is remembered only after staying on it for 15 seconds, or when chosen by a tap.
- Notifications: a new rule group Nearby events with two rules. Earthquake notifies about an earthquake of at least the chosen magnitude (2.0 to 6.0) within the chosen distance (50, 100, 300, 500 or 1000 km), each earthquake once. Lightning notifies about strikes within 10, 25, 50 or 100 km. The notifications look like warnings: the earthquake mark in the magnitude colour or the bolt in the colour of the strike's age and one bold line, "Zemetrasenie M 3,1 · Tučapy, Česko" or "Blesky 18 km JV · Trnava"; expanded, the time, distance and direction and depth with the class of the earthquake ("4. 12. 23:34 · 214 km SZ · hĺbka 2 km"), or the last strike and the number of strikes ("Posledný blesk 16:02 · 24 bleskov za 30 min") with a note that the data can be up to 30 minutes behind. Only a new event makes a sound: further strikes of the storm (closer, more of them) update the same notification silently, and a sound comes again at the earliest after 15, 30, 60 or 120 minutes. Lightning notifications go away an hour after the last strike, earthquake ones after a day. They have their own channel Nearby events, which pops up like warnings (in the system settings it can be allowed to override Do Not Disturb, without any new permission), and their own group for each place, under a header such as "Udalosti v okolí · Petržalka" when there are two or more. Both work for the active place or the chosen saved places like the other rules and are checked in the usual background refresh (at most every 15 minutes). A tap opens Alerts on the Nearby events tab with that earthquake or storm open. The rule editor notes that lightning data can be up to about 30 minutes behind, so this is not an early warning.
- Settings: a new section Nearby events. Area sets one radius for all events (100, 300, 500, 1000 or 2000 km, 1000 km by default; an area chosen in an earlier test build carries over); under Earthquakes the minimum magnitude (2.0 to 5.0) and the period (1, 3 or 7 days); under Lightning the period (15, 30, 60 or 120 minutes, 30 by default). The open tab reloads after a change.

### Fixed

- The footer line with the data sources no longer runs off the right edge of the screen (on Now, Alerts and the other screens): it names the sources briefly (Open-Meteo · MeteoAlarm · EFFIS · More) and wraps onto more centred lines when needed, also with larger text; the licences and full credits are in More.
- Alerts, the footer: Open-Meteo is credited only when the alerts include the local estimates, which are computed from its forecast; the official alerts, the fire danger and the nearby events do not come from Open-Meteo.
- Alerts, Nearby events map: the map zooms in two steps closer than before, and Zoom in on the map goes closer for storms and fires (and a little for earthquakes). The legend (i) says that the World view shows earthquakes from M 4.5 from the whole world, while lightning and fires are loaded only around the place (up to 2000 km).
- Alerts, opening from elsewhere: a tap on an alert on Now opens Alerts on the Alerts tab with that alert open (before, it opened the remembered tab with nothing open). Every way in (an alert notification, the summary of alerts, a nearby event notification and its summary, the fire danger tile and notification) opens the right tab and item, also when the app is already open and when two notifications are tapped one after the other, and closes whatever was open before. Turning the phone or returning from recent apps no longer opens the item of an old notification again.
- Forecast and Air quality and pollen, the expanded day: the cursor reaches 24:00 (the first hour of the next day). In Air quality and pollen the curves now run on to midnight too, and the day band follows sunrise and sunset exactly as on the Sun and Moon screen.
- Alerts: the tabs Warnings and Nearby events share the width equally, with the labels centred.
- Day bands in the charts (the expanded day, the widget Day by hours, the long-term forecast, the Sun and Moon screen) run from sunrise to sunset as the Sun and Moon screen calculates them. Before, they covered whole hours, so they could start or end up to an hour off.
- Forecast, the expanded day, and the widget Day by hours: the curves run on to midnight. The values are for the full hours, so the lines used to end at 23:00 and the last hour stayed empty; now they continue to 0:00 of the next day when the forecast has it.

### Changed

- Alerts, Nearby events map: the bubble of a tapped earthquake, storm or fire shows the app's own icon (the seismogram, the bolt or the flame of the pills and cards) in the colour of the magnitude or age, instead of an emoji.
- Alerts: in English the first tab is called Alerts instead of Warnings. The opened alert has no close cross any more; a tap on its header closes it, and the level stays at the end of the header.
- Sea data: the charts mark the daylight, from sunrise to sunset, with a lighter band.
- Forecast: with humidity chosen, the title reads Humidity and dew point.
- Forecast, humidity: each day shows the highest and the lowest dew point with its icon, larger and in the colour of the temperature, instead of one average value with the words "Dew point".
- Test builds: the debug build is called Perun Debug and installs next to Perun Weather, with its own locations, settings and widgets. All debug builds share one signature, so a new one installs over the previous one without uninstalling.

## [1.5.2] - 2026-12-02

### Changed

- Current location: while the app is on the screen, the position follows the movement instead of a check every minute: a new position after every 300 m, at most once a minute. Android rests the GPS while the phone stands still, so on foot a position comes about every four minutes and by train or car every minute. In the background the refresh rules stay as they were.
- 6 days and Next 6 hours: they can be made two rows high. The row of chosen values is then left out and, where the columns need the room, the time of the update too; the columns keep their size and their place above the bottom.
- Widgets 6 days and Next 6 hours with a clock: the columns keep their size and their place when the date is turned off or the widget gets lower. Two rows high they leave out the row of chosen values, the time of the update and the refresh button.
- Widgets 6 days and Next 6 hours with a clock: from three rows of height a row of 3 chosen values (4 on a widget about five cells wide) stands between the clock and the columns, as in the widgets without a clock, and the free room is shared above and below it. The single value under the columns is gone, and the settings offer the four values instead of the bottom row. At 5 x 3 the time is a little smaller to make room for the row.
- Next 6 hours with a clock: the row of the apparent temperature is gone, the columns show the time, the weather and the temperature.

## [1.5.1] - 2026-11-30

### Fixed

- Widgets with a clock: the date follows the language of the app instead of the language of the system, and changes shortly after midnight (within ten minutes) and after a change of the time or the time zone.
- Compact with clock 4 x 1: the date is always short (Po 30. 11.), so the place has room.
- Precipitation and storms 5 x 1: the lines of text are placed by the height of the widget, so the top line is no longer cut.
- Current location: a last known position of the system is used only when it is at most 15 minutes old and newer than the one of the card. Before, a position of a few hours could move the card back along the way.

### Changed

- Widgets with a clock: the date is larger; its lower edge stays where it was and the time is a little smaller. At three cells and in 6 days and 6 hours with clock, the weather keeps to the line of the time, so the long date passes under it.
- Current location: while the app is on the screen, the precise position is checked every minute, not only when the app opens. A precise position may take up to 15 seconds (before 10).
- Current location in widgets: a widget refresh takes a new position at most as often as the background refresh of the app (its interval in Settings, 30 minutes with Never); the refresh button of a widget still takes the precise position at once.
- 6 days with clock and 6 hours with clock 4 x 2: the weather in words is left out.
- Sources of a location (the pencil): Save keeps the list open. A tap outside, Back or Close closes it; with changes that are not saved, it asks first and offers Close without saving.

## [1.5.0] - 2026-11-28

### Fixed

- Notifications: the warnings and rules of a place that is no longer saved go away, at once when the place is removed and otherwise at the next background refresh. Before, they stayed until the warnings ended, for example under a fixed place replaced by the Current location.

### Added

- Current location: a saved place that follows where you are. It is added in Add location with Follow my location, at most once, and can be moved in the list like the other places; removing it stops following the position. The card and the header show the location mark and Current location with the time of the last position.
- Current location: the position is taken when the card is added, when the app opens and when a widget is refreshed with its button (precise, from GPS), and at each background refresh and widget update (power-saving, from the network and Wi-Fi). The coordinates move after 300 m, and the name of the place is looked up again after more than 2 km. Only the last position is kept, rounded to about 100 m, without any history.
- Current location: rules, widgets, notifications and the sources of the place stay with the card when it moves. The forecast model is Best match and can be changed; the alert sources follow the country of the position.
- Current location in widgets and notifications: in every location picker (widgets, alerts, rules, summaries, current conditions, background refresh) it comes right after the active location as Current location (place), with the location mark in the lists of check boxes and in the location chips of the widget settings. Widgets that show it have the location mark of the app after the place; notifications have the sign ⌖ after the place.
- Add location: the two buttons are Save the place where I am and Follow my location, each with an (i) that explains the difference with a small picture of a trip.
- Current location: after adding it without the permission to use the position in the background, a dialog leads to Allow all the time in the system settings. The sources of the card show whether the background position is allowed and whether the app has only the approximate position.
- Widgets: Compact with clock, from 2 x 1 to 5 x 2, with the time and the date of the system clock (they run without the app), the weather, the place with the warning and one chosen value. Four clock styles, a short or long date or none; a small alarm mark beside the time while an alarm is set. A tap on the time opens the clock app, on the date the calendar.
- Widgets: 6 days with clock and 6 hours with clock, from 4 x 2, with the clock, the current weather and six columns of days or hours. From three rows of height a bottom row can show one more value (wind, precipitation, pressure and others).
- Widgets: Precipitation and storms, from 1 x 1 to 5 x 2: the nowcast for up to two hours as bars, the radar circle with storm cells and lightning nearby, the nearest storm with its distance and direction, and the warning of the place. Range 25, 50 or 100 km.
- Widgets: two new backgrounds, Opaque and Frosted glass, in every widget with a choice of background.

### Changed

- First run: Add location opens the adding of a place directly, without the empty list; the back arrow closes it.
- Save the place where I am asks for the precise position too (the approximate one stays possible).
- Locations: each card shows the current weather of the place at the left, the symbol and the temperature of the Now screen with the model and sources of the place. The warning mark stays as before, and the drag handle moved to the right edge.
- Locations: a card is removed by swiping it to the left, instead of the cross. For a few seconds a row offers Undo, which returns the place to its position. The last place cannot be removed; screen readers offer Remove location as an action of the card.
- Adding a location: the button that adds a fixed place at the current position moved to the search, as Save the place where I am.
- Day by hours widget: the temperature and dew point use the same scale at least 4 °C (7.2 °F) wide as the expanded day of Forecast.
- Backup: it contains the settings of every widget by kind, and after a restore on a new phone a newly placed widget of the same kind gets them prefilled. Caches and temporary states are left out of the backup.

## [1.4.2] - 2026-11-27

### Changed

- Forecast, expanded day: when the temperature or the dew point of a day differs by less than 4 °C (7.2 °F), the scale of its row is 4 °C wide with the curve in its middle, so changes of a few tenths of a degree no longer look like large swings. The curve and the values do not change.

## [1.4.1] - 2026-11-26

### Changed

- Notifications of warnings: the persistent alert notification shows one notification for each warning, as the cards of the Alerts screen, instead of one for each kind of hazard. Two warnings of snow with different levels or times are two notifications.
- Notifications of rules: a rule notification belongs to the group of its place, below the warnings of the place. Two or more notifications of a place are grouped under the header of the place; a single notification names its place in the line.
- Notifications of rules: a rule notification goes away when the rule is no longer fulfilled. Its end comes from the hourly forecast (weather, air quality and pollen) or, for weather events, from the weather codes; the expanded notification shows it.
- Notifications of rules: removing a rule or moving it to another place removes its notification; an edited rule is evaluated again and notifies when it is fulfilled.
- Alerts: a tap on the header of the details of a warning closes them, as the cross does.
- Forecast, sea and Sun and Moon charts: the days are labelled in one form that stays the same wherever the chart is scrolled: the short name of the day with the date when it fits a whole day, otherwise the date only.

### Fixed

- Notifications of rules from 1.4.0 that stayed outside the groups are removed at the first background refresh.

## [1.4.0] - 2026-11-26

### Added

- Alerts: a tap on a bar of the chart or on a warning in the overview opens its details in place: the short name of the hazard and the level, the validity with the time to its start or end, the name of the warning, its description, advice and area, the issuer with a link, the sources and the time of the update. A warning sent in more languages has a language switch; the language of the app comes first, then English.
- Alerts, chart: a short tap on the icons names the hazards; the (i) under the icons explains the chart.
- Notifications: a new option, Persistent alert notification. While a place has valid or coming warnings, a header with the name of the place stays in the shade, and under it one notification for each kind of warning. Only a new warning makes a sound, and the notifications go away when their warnings end.
- Notifications: a tap on a warning opens the Alerts screen with the details of that warning.

### Changed

- Alerts: a new installation turns on all alert sources: local estimates, MeteoAlarm, LibreWXR and the FOSS public alert server. An update keeps the sources chosen before.
- Alerts: MeteoAlarm, LibreWXR and the FOSS public alert server read every warning from its whole CAP message. The kind of the hazard comes from the codes of the message, so an icing warning gets the ice icon in every source, and a warning of two hazards (for example freezing rain and blowing snow) shows both. The text is in the language of the app when the message has it, otherwise in English.
- Alerts: the same warning from MeteoAlarm, LibreWXR and the FOSS public alert server is shown once, with all its sources. Warnings are joined by the identifier of their CAP message, not by their text. An updated or cancelled warning removes its older version. Official warnings are one group, local estimates another.
- Alerts, chart: one row for each kind of hazard; the warnings of a row follow each other, a higher level lies on top. Warnings valid now come first, then the higher levels. A warning of more hazards shows up to three icons side by side.
- Alerts: the list under the chart is the Alerts overview, with short cards. Empty texts such as "No further information available" are left out.
- Notifications of warnings: one line with the icon in the colour of the level, the short name and the level; the place is in the header, or in the line when the place has only one notification. Expanded: the validity and the description in the language of the app. The notifications of one place are grouped, sorted from the highest level, and go away when their warnings end.
- Notifications of warnings: the same warning from more sources is announced once. An update of a warning is announced again only when its level rises. Warnings already announced by 1.3 are not announced again.
- Now, the alert chip, the mark of a place in the list of places and the widgets use the same warnings as the Alerts screen, grouped by the kind of the hazard and the level.
- Alerts: whole CAP messages are kept on the phone until they expire, so a refresh downloads only new warnings. One refresh downloads at most 48 new messages for a place; the rest follow at the next refresh, and the list says it may be incomplete.

### Fixed

- Alerts: MeteoAlarm read the issuer of at most eight warnings of a place; now every warning has it.
- Alerts: warnings of the German weather service (DWD) without a MeteoAlarm level get their level from the DWD severity, which is one step lower than at other issuers.
- Alerts: green MeteoAlarm warnings are not shown.

## [1.3.1] - 2026-11-25

### Added

- Meteogram widget: the precipitation bars are coloured by the kind of precipitation: rain, showers, snow and rain with snow.
- Alerts, details of a MeteoAlarm warning: the issuer is shown. Its name is a link to the page of the warning when MeteoAlarm gives one, and plain text when it does not.
- Now, wave tile: the direction of the waves shows the degrees beside the point of the compass, for example NW · 322°.

### Changed

- Alerts, chart: the icon of the hazard stands above a bar instead of text.
- Meteogram widget: a tap opens Now for the place of the widget, not Forecast. The refresh control is separate.

### Fixed

- Alert icons: an alert of the shared snow and ice group is drawn by its own name. An icing warning no longer gets the snowflake because its general headline says "Snow-ice". A headline alone does not decide between snow and ice; it is used only when the name of the alert does not say.

## [1.3.0] - 2026-11-24

### Added

- Widgets: every widget that shows a place shows the strongest official warning of the period it covers, and at an equal level the one that starts first: the next 24 hours in Compact, Sun and Moon, and Air and pollen, six hours in Next 6 hours, the hours of the chart in Meteogram, six days in 6 days and the shown day in Day by hours.
- Sun and Moon, and Air and pollen widgets: the warning stands behind the name of the place. These widgets download the warnings at most once in 25 minutes.
- Compact, Next 6 hours and 6 days widgets: the pressure icon shows the trend of the pressure as on Now; without a known trend it shows a gauge.
- Now, storms tile: the help explains the dots of the storm cells on the radar and their colours by radar reflectivity.
- Air quality and pollen, expanded day: a swipe over the header of the chart opens the next or the previous day.
- Sun and Moon: a tap on the change of the day length, the time the Moon is above the horizon or the phase explains the value in words. A day as long as the day before has its own wording.
- Forecast, cloud cover: an (i) button beside the heading explains the daily value.

### Changed

- Icons: one set of outline icons for the app, the widgets and the notifications. The line is 1.75 of the 24 grid and at least 1.0 dp, and the drawings are fitted to their key shapes, so that icons of one size look equally large. Warnings have their own icons by the type of the hazard, taken from the code of the warning where the issuer sends it.
- Now: the tile graphics are 40 dp drawings with the line of the icons; the day arc and the UV and air quality scales are 64 x 40 dp. The glow behind the weather symbol is left out.
- Now: the wind and wave tiles show an arrow instead of a compass, in the colour of the Beaufort scale or of the wave height. The sea temperature tile shows a thermometer on a wave, the sea level tile a wave with the arrow of the trend.
- Now and Forecast: the daily cloud cover is the median of the hours between sunrise and sunset instead of the mean of the whole day.
- Now, precipitation tile: rain and snow stand on one line, separated by a comma, and the line shrinks only when it does not fit.
- Forecast: the compass is replaced by the arrow of the wind direction, in the list of days and in the expanded day. The pressure row and the pressure mode have a gauge icon.
- Forecast, expanded day, and Air quality and pollen, expanded day: the curves start just above the bottom of their row, as in the Day by hours widget.
- Forecast: the footer names what was filled in from Best match and what from GFS. Now and Ensemble use the same wording, "Filled in from Best match: ...".
- Ensemble: the precipitation probability is the forecast of the model, without a band; the tip and the help of the chart are shorter.
- Air quality and pollen: the description of a kind of pollen leaves out the word "Pollen".
- Settings, units: one card with a divider instead of two cards.
- Meteogram widget at two rows: the icons of the axes are 12 dp.
- Sun and Moon widget, the Moon in one row: rise and set at four cells, and the trend as well when there is room.
- Sun and Moon screen: the Moon of the phase row is drawn as an icon, with the line of the other icons.

### Fixed

- 6 days and Day by hours widgets: the warning followed different rules from the other widgets and could be missing while Next 6 hours showed it.
- Sun and Moon widget, the Moon at four cells in one row: only the rise was shown.

## [1.2.0] - 2026-11-23

### Added

- Settings: the Day by hours, Air and pollen, and Sun and Moon widgets can be set in the app, with the same form as on the screen that opens from the home screen.
- Meteogram widget: the wind direction as a row of arrows above the plot, in the colour of the wind line; it is chosen in the widget settings.
- Compact, Next 6 hours and 6 days widgets: an arrow behind the wind speed and the gusts points to where the wind blows to.
- Ensemble: with the uncertainty band on, the lines and bars show the ensemble median (P50). The tip and the help of a chart say so and name the quantities that the ensemble does not have and that are taken from the model.
- Forecast, expanded day: a swipe to the left or right over the name of the day opens the next or the previous day.

### Changed

- Now: the Sun tile draws the day arc of the Sun and Moon widget. In both, the Sun is drawn over the sunrise and sunset dots, and in the widget it stays inside the picture.
- Now: the alerts in the header are always shown; they are no longer an item in the list of tiles.
- Settings, tiles of Now: the tiles are listed in two columns and are dragged across and down; the help text is shorter.
- Settings: the notes of background refresh, charts and forecast, notifications and the widget settings are behind (i) buttons, and the buttons are pills across the width.
- Widget settings: dividers between the sections; the note about refreshing is left out.
- Forecast, expanded day, and the Day by hours widget: precipitation is drawn as bars. On a day with snow, marks under the bars show the kind of precipitation: a snowflake, a drop, or a drop with a snowflake for rain with snow.
- Forecast, expanded day, and the Day by hours widget: the compass icon of the wind direction row is white.
- Ensemble: the quantities filled in from Best match are named in the footer of the screen instead of the header of every chart.

## [1.1.1] - 2026-11-21

### Changed

- UV icon: an outlined sun with the letters UV below it, in the app and in the widgets.
- Now: the day summary shows its icons and values in white.
- Now: the wave tile has a shorter line for the direction of the waves.
- Forecast: the humidity drop in the list of days carries the percent sign, as on the humidity tile on Now.
- Forecast, expanded day, and the Day by hours widget: the row icons are white; the compass keeps its green arrow.
- Moon help sheets: the lit share of the disc in percent beside the four main phases.
- Meteogram widget: larger icons above the value axes.
- Compact, Sun and Moon, and Air and pollen widgets: 10 dp at the sides, as in the Meteogram widget, and the values reach the right edge instead of leaving the spare room there.
- Compact and Sun and Moon widgets at two rows: the size of the picture follows the height, so five cells show it as large as four. The two columns of values of the Sun and Moon widget stay close together.

### Fixed

- Day by hours widget: a tall widget drew its chart cut short and stretched. The chart keeps its proportions now.

## [1.1.0] - 2026-11-20

### Added

- Day by hours widget: the hours of one day as a chart with the rows of the expanded day on Forecast; the rows are chosen in the widget settings. Arrows switch the day, a line marks the current time and the header shows the official alert valid now. A tap opens Forecast with the shown day expanded.
- 6 days widget.
- Air and pollen widget: the air quality index or the pollen as the main value, chosen in the widget settings, for sizes from one cell up. Small sizes show a gauge with the rating and the place; wider ones add pollutants or the strongest kinds of pollen; the large sizes add a 24-hour band, the other value under it and up to six pollutants or kinds of pollen. A tap opens Air quality, on the pollen mode for a pollen widget.
- Sun and Moon widget: the chosen body for sizes from one cell to five cells by two rows, with the symbols of the Sun and Moon screen. A tap opens that screen.
- Meteogram widget: six more quantities.

### Changed

- Widgets draw the weather symbols and the quantity icons of the app.
- Compact widget: separate layouts for one row, two cells and three cells, a bold place with the alert beside it, a refresh button where it fits and the time of the update in the wide form.
- Meteogram widget: value axes with icons, a faint grid, days on the time axis and a cloud band that is always visible; usable at two cells.
- Wide widgets show a fourth value.
- Widget settings: unified widget names, the new widgets in the list, and the note about adding a widget behind the (i) button.

## [1.0.6] - 2026-11-17

### Added

- Locations: the list of saved places shows a mark in front of the remove button for every place that has an official alert. It uses the icon and the colour of the alert on Now, and shows +N when the place has more alerts. The list loads the alerts of the sources chosen for each place when it opens, without local estimates; when a source fails, the place has no mark.
- Sun and Moon: the change of the day length and the time the Moon is above the horizon.
- MeteoAlarm: a note that the alerts can be delayed against www.meteoalarm.org, and the origin of the warning area outlines in the data sources.

### Changed

- MeteoAlarm: a place gets the alerts of the warning areas it lies in. The position is checked against simplified outlines of the areas that are bundled with the app; names decide only where the position cannot, for example for a country without outlines. See NOTICE.txt in the app assets for the origin of the outlines.
- Sun and Moon: the Moon tile lists moonrise, time above the horizon, moonset, phase and trend, in this order.
- Sea level help: the same extreme markers as in the legend, and labels without the text triangles.
- The data sources line shows MeteoAlarm on the same line as Open-Meteo.

### Fixed

- A place that was saved without a country, for example when the coordinates were entered without a connection, gets its name and country when the lookup is repeated after the connection returns.

## [1.0.5] - 2026-11-15

### Added

- Now: a long press on the feels-like temperature, or on the dot in front of it, opens a help sheet with the current value on a colour scale and seven bands from freezing to hot. A tap on the dot shows the value with its band. The bands are a guide of this app, not an official standard.
- Sea level chart: a tap on a legend item hides or shows the markers of the model maximum or minimum.

### Changed

- Sea charts: the help sheet is shorter. It says that the values are modelled and explains the controls, including the Now button.
- Charts: the help of the visibility chart no longer lists bands that the chart does not show.
- Sun and Moon: a new solar noon icon, an arc above the horizon with the Sun at its top, which no longer resembles the UV icon.
- Moon help sheets on Now and on Sun and Moon: the four main phases are drawn next to their names instead of a text list. On Now they are drawn for the northern hemisphere.

### Fixed

- Now reloads after returning to the app when the shown data is older than 5 minutes. It used to keep the old values although the background refresh had already downloaded new ones.
- With sea data switched on, the sea tiles on Now appear together with the rest of the screen and no longer disappear for a moment during a refresh.
- MeteoAlarm: a location saved without a region, which could happen when it was added from the current position, received the alerts of the whole country. Such a location is now matched by its district or name.

## [1.0.4] - 2026-11-14

### Added

- A long press on the app icon offers shortcuts to Now, Forecast, Maps and Alerts. They appear after the first start of this version.
- Sea level chart: a legend for the model maximum and model minimum markers.

### Changed

- There is no preset location any more. Until the first location is added, the app only offers adding one. If you used only the preset Bratislava and never added or reordered a location, add it again after updating.
- Hourly forecast detail: the precipitation value at the cursor follows the type of precipitation. It shows the snow depth for snow, the amount in liquid units for rain, and both for rain with snow.

### Fixed

- Local alert estimates are computed in the same way on Now and on Alerts, so an estimate shown on Now is also listed on Alerts. Both screens use the forecast model selected for the location and the same validity windows; Now and notifications no longer report an estimate whose window has already passed.

## [1.0.3] - 2026-11-12

### Fixed

- Precipitation nowcast: the minutes in the headline (for example rain starts in 20 min) are counted from the current time, not from the last radar frame, so they are no longer too long by the age of that frame.
- A radar frame older than 20 minutes is no longer used; the app uses the Open-Meteo forecast instead.
- The radar nowcast is accepted when the service provides a horizon shorter than 60 minutes (at least 30 minutes), instead of silently switching to the Open-Meteo fallback.
- The headline says how long rain will last at least, and reports rain with breaks instead of claiming that it lasts at least an hour.

## [1.0.2] - 2026-11-12

First signed release build. Contains everything developed after 1.0.0.

### Added

- Four independent alert sources that can be combined freely: local (computed in the app), MeteoAlarm (Europe), LibreWXR (world) and the FOSS Public Alert Server (world, meteorological alerts only). Each source is shown separately under its own heading, without merging duplicates. The choice applies to Now, notifications and widgets.
- Info buttons that explain the alert sources and why European sources can show the same official alert more than once.
- The touch cursor on charts shows the titles of the alerts active at that time, or a note that there is no alert.
- Swipe navigation outside the graph area: on Now between saved locations, on Forecast and Air quality between parameters. Horizontal graph panning is unchanged.
- A notification rule can apply to several locations at once.
- Forecast: when the selected model has no precipitation probability, it is filled in from the Best match model and the forecast note says so.

### Changed

- Meteogram widget: temperature in red, with the highest and lowest value of every day; icons with values placed directly at the curves (thermometer, drop, umbrella for probability, separate icons for wind and gusts) and kept clear of curves, bars and each other where possible; the legend row and the inner grid were removed.
- Compact widget: the narrowest size shows only the icon and temperature, larger sizes show the location and the selected parameter in larger type.
- Current conditions and meteogram widgets show an alert symbol in the severity colour next to the location instead of alert text.
- New rain drop and snowflake icons for precipitation; other weather icons made consistent. Existing app icons are reused for probability, humidity and dew point.
- Alert source labels shortened to MeteoAlarm (Europe), LibreWXR (world) and FOSS Public Alert Server (world).
- Sun and Moon tiles show values in regular weight; empty chart states use the same bold style as alerts.
- New fan-shaped icon for the ensemble settings.

### Performance

- Alert responses are cached for 5 minutes like the other data; pull-to-refresh still reaches the network and stale alerts are never shown after a network failure.
- FOSS alert details are downloaded four at a time.
- Neighbouring saved locations are loaded in the background, so swiping to them is faster.
- Cached responses older than two days are removed at start.

## [1.0.1] - 2026-11-12

Internal version number only, no build was published.

## [1.0.0] - 2026-11-11

### Added

- English (British) localisation next to Slovak, selectable in Settings, Language, or following the system; the app restarts when the language changes.
- Translation checks run in the build, locale-aware dates and numbers, language note and updated README.

### Changed

- `versionCode` is the number of minutes since 2026-01-01 UTC at build time; the About page shows the version with the build number.

## 0.x

Pre-release development builds, not listed in detail.
