# Data Source and Known Network Gaps

## Source and snapshot

The bundled station network is based on [`mostafa-kheibary/tehran-metro-data`](https://github.com/mostafa-kheibary/tehran-metro-data), specifically its `data/stations.json` dataset. The project records the bundled snapshot as verified on **2026-10-10**. The upstream repository identifies its dataset license as MIT; consult the upstream repository for the authoritative license text and terms.

The bundled JSON contains 150 station records. The application excludes records marked `disabled: true`, leaving **133 open station records** in the graph.

## Graph construction

`StationRepository.parseNetwork` applies these rules:

1. Stations marked disabled are excluded.
2. A relation becomes a graph edge only when the related station also exists in the open-station set.
3. The two stations must share at least one metro line.
4. Duplicate undirected station pairs are de-duplicated; an edge is created for each shared line.

These rules intentionally avoid inventing connections through disabled stations or cross-line relations that do not represent a shared-line adjacency.

## Connectivity in the bundled snapshot

Using the same open-station and shared-line adjacency rules as the application, a graph traversal from `Tehran (Sadeghiyeh)` reaches **124 of the 133 open stations**. The other **9 stations** are disconnected from that component in this snapshot:

- `Emam Khomeini Airport`
- `Chaharbagh`
- `Shohada-ye Dowlat Abad`
- `Kiyan Shahr`
- `Be'sat`
- `Shahid Rezaei`
- `Basij`
- `Ahang`
- `Chehel Tan-e Doulab`

This is a property of the bundled upstream data and the graph rules above. MetroGuide does not silently add edges to connect these stations to the rest of the network. A route may still exist within a disconnected component if its stations are connected to each other.

## Known limitations

- **Static data:** the app does not fetch live station closures, service disruptions, or network changes.
- **Disconnected stations:** the nine stations listed above cannot be reached from the component containing `Tehran (Sadeghiyeh)` using this snapshot and the app's edge rules.
- **Cross-line transfers:** a relation is not treated as a transfer unless the connected stations share a line under the current graph model. In particular, the upstream snapshot's disabled-station references do not create an active interchange edge.
- **Travel times:** the dataset does not provide verified per-segment journey times, so the app reports station and transfer counts rather than estimated minutes.

## Validation

The repository includes unit tests under `app/src/test/` for station lookup, repository/data consistency, route calculation, journey state, selection state, and route persistence encoding. Run them with the Gradle command in the main [README](README.md).
