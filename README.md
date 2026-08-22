# Hide Ground Items
Hides the 3D models of all or specific ground items.

## Features

- Right-click option to Hide Item
- Configurable hotkey to quickly show and hide items
- Optional custom profiles to hide items in specific areas only

## Screenshots

![Sailing](images/hgi-arax.png)

![Sailing](images/hgi-sidepanel-profiles.png)

![Sailing](images/hgi-chicken-menu.png)

![Sailing](images/hgi-hiding-bones.png)

![Sailing](images/hgi-chicken-region.png)




![Sailing](images/hgi-sidepanel-search.png)

![Sailing](images/hgi-arax-profile.png)



![Sailing](images/hgi-sidepanel-profile-edit.png)




## Custom profiles

Profiles of hidden item presets created by others or yourself can be imported or exported.
You can copy an existing JSON string and select **Import** inside the plugins sidepanel to load someone elses config, or select **Copy**  on one of your existing profiles to "export" the JSON to your clipboard to share with others. Profiles can be game-wide or just applied to specific regions.

These profile templates below are some working examples that you can copy and import in to hide some common drops in specific areas.

### Araxytes

```json
{"format":2,"name":"Araxytes","hiddenItemIds":[199,201,203,209,554,555,556,557,1301,1371,4289,4290,5104,5106,5321,5323,17787,19222],"regionIds":[14745],"tiles":[],"polygons":[[{"x":3196,"y":3359,"plane":0},{"x":3196,"y":3358,"plane":0},{"x":3195,"y":3357,"plane":0}]]}
```

### Spectres (Deepfin)

```json
{"format":2,"name":"Spectres (Deepfin)","hiddenItemIds":[199,200,201,202,203,204,205,206,1353,1354,1623,1624,5281,13780,14707,15196,15197,15198,15199,16317],"regionIds":[],"tiles":[{"x":2052,"y":9201,"plane":0},{"x":2052,"y":9202,"plane":0},{"x":2052,"y":9203,"plane":0},{"x":2052,"y":9204,"plane":0},{"x":2052,"y":9205,"plane":0},{"x":2052,"y":9206,"plane":0},{"x":2052,"y":9207,"plane":0},{"x":2052,"y":9208,"plane":0},{"x":2052,"y":9209,"plane":0},{"x":2052,"y":9210,"plane":0},{"x":2052,"y":9211,"plane":0},{"x":2052,"y":9212,"plane":0},{"x":2052,"y":9213,"plane":0},{"x":2052,"y":9214,"plane":0},{"x":2053,"y":9201,"plane":0},{"x":2053,"y":9202,"plane":0},{"x":2053,"y":9203,"plane":0},{"x":2053,"y":9204,"plane":0},{"x":2053,"y":9205,"plane":0},{"x":2053,"y":9206,"plane":0},{"x":2053,"y":9207,"plane":0},{"x":2053,"y":9208,"plane":0},{"x":2053,"y":9209,"plane":0},{"x":2053,"y":9210,"plane":0},{"x":2053,"y":9211,"plane":0},{"x":2053,"y":9212,"plane":0},{"x":2053,"y":9213,"plane":0},{"x":2053,"y":9214,"plane":0},{"x":2054,"y":9201,"plane":0},{"x":2054,"y":9202,"plane":0},{"x":2054,"y":9203,"plane":0},{"x":2054,"y":9204,"plane":0},{"x":2054,"y":9205,"plane":0},{"x":2054,"y":9206,"plane":0},{"x":2054,"y":9207,"plane":0},{"x":2054,"y":9208,"plane":0},{"x":2054,"y":9209,"plane":0},{"x":2054,"y":9210,"plane":0},{"x":2054,"y":9211,"plane":0},{"x":2054,"y":9212,"plane":0},{"x":2054,"y":9213,"plane":0},{"x":2054,"y":9214,"plane":0},{"x":2055,"y":9201,"plane":0},{"x":2055,"y":9202,"plane":0},{"x":2055,"y":9203,"plane":0},{"x":2055,"y":9204,"plane":0},{"x":2055,"y":9205,"plane":0},{"x":2055,"y":9206,"plane":0},{"x":2055,"y":9207,"plane":0},{"x":2055,"y":9208,"plane":0},{"x":2055,"y":9209,"plane":0},{"x":2055,"y":9210,"plane":0},{"x":2055,"y":9211,"plane":0},{"x":2055,"y":9212,"plane":0},{"x":2055,"y":9213,"plane":0},{"x":2055,"y":9214,"plane":0},{"x":2056,"y":9201,"plane":0},{"x":2056,"y":9202,"plane":0},{"x":2056,"y":9203,"plane":0},{"x":2056,"y":9204,"plane":0},{"x":2056,"y":9205,"plane":0},{"x":2056,"y":9206,"plane":0},{"x":2056,"y":9207,"plane":0},{"x":2056,"y":9208,"plane":0},{"x":2056,"y":9209,"plane":0},{"x":2056,"y":9210,"plane":0},{"x":2056,"y":9211,"plane":0},{"x":2056,"y":9212,"plane":0},{"x":2056,"y":9213,"plane":0},{"x":2056,"y":9214,"plane":0},{"x":2057,"y":9201,"plane":0},{"x":2057,"y":9202,"plane":0},{"x":2057,"y":9203,"plane":0},{"x":2057,"y":9204,"plane":0},{"x":2057,"y":9205,"plane":0},{"x":2057,"y":9206,"plane":0},{"x":2057,"y":9207,"plane":0},{"x":2057,"y":9208,"plane":0},{"x":2057,"y":9209,"plane":0},{"x":2057,"y":9210,"plane":0},{"x":2057,"y":9211,"plane":0},{"x":2057,"y":9212,"plane":0},{"x":2057,"y":9213,"plane":0},{"x":2057,"y":9214,"plane":0},{"x":2058,"y":9201,"plane":0},{"x":2058,"y":9202,"plane":0},{"x":2058,"y":9203,"plane":0},{"x":2058,"y":9204,"plane":0},{"x":2058,"y":9205,"plane":0},{"x":2058,"y":9206,"plane":0},{"x":2058,"y":9207,"plane":0},{"x":2058,"y":9208,"plane":0},{"x":2058,"y":9209,"plane":0},{"x":2058,"y":9210,"plane":0},{"x":2058,"y":9211,"plane":0},{"x":2058,"y":9212,"plane":0},{"x":2058,"y":9213,"plane":0},{"x":2058,"y":9214,"plane":0},{"x":2059,"y":9201,"plane":0},{"x":2059,"y":9202,"plane":0},{"x":2059,"y":9203,"plane":0},{"x":2059,"y":9204,"plane":0},{"x":2059,"y":9205,"plane":0},{"x":2059,"y":9206,"plane":0},{"x":2059,"y":9207,"plane":0},{"x":2059,"y":9208,"plane":0},{"x":2059,"y":9209,"plane":0},{"x":2059,"y":9210,"plane":0},{"x":2059,"y":9211,"plane":0},{"x":2059,"y":9212,"plane":0},{"x":2059,"y":9213,"plane":0},{"x":2059,"y":9214,"plane":0},{"x":2060,"y":9201,"plane":0},{"x":2060,"y":9202,"plane":0},{"x":2060,"y":9203,"plane":0},{"x":2060,"y":9204,"plane":0},{"x":2060,"y":9205,"plane":0},{"x":2060,"y":9206,"plane":0},{"x":2060,"y":9207,"plane":0},{"x":2060,"y":9208,"plane":0},{"x":2060,"y":9209,"plane":0},{"x":2060,"y":9210,"plane":0},{"x":2060,"y":9211,"plane":0},{"x":2060,"y":9212,"plane":0},{"x":2060,"y":9213,"plane":0},{"x":2060,"y":9214,"plane":0},{"x":2061,"y":9201,"plane":0},{"x":2061,"y":9202,"plane":0},{"x":2061,"y":9203,"plane":0},{"x":2061,"y":9204,"plane":0},{"x":2061,"y":9205,"plane":0},{"x":2061,"y":9206,"plane":0},{"x":2061,"y":9207,"plane":0},{"x":2061,"y":9208,"plane":0},{"x":2061,"y":9209,"plane":0},{"x":2061,"y":9210,"plane":0},{"x":2061,"y":9211,"plane":0},{"x":2061,"y":9212,"plane":0},{"x":2061,"y":9213,"plane":0},{"x":2061,"y":9214,"plane":0},{"x":2062,"y":9201,"plane":0},{"x":2062,"y":9202,"plane":0},{"x":2062,"y":9203,"plane":0},{"x":2062,"y":9204,"plane":0},{"x":2062,"y":9205,"plane":0},{"x":2062,"y":9206,"plane":0},{"x":2062,"y":9207,"plane":0},{"x":2062,"y":9208,"plane":0},{"x":2062,"y":9209,"plane":0},{"x":2062,"y":9210,"plane":0},{"x":2062,"y":9211,"plane":0},{"x":2062,"y":9212,"plane":0},{"x":2062,"y":9213,"plane":0},{"x":2062,"y":9214,"plane":0},{"x":2063,"y":9201,"plane":0},{"x":2063,"y":9202,"plane":0},{"x":2063,"y":9203,"plane":0},{"x":2063,"y":9204,"plane":0},{"x":2063,"y":9205,"plane":0},{"x":2063,"y":9206,"plane":0},{"x":2063,"y":9207,"plane":0},{"x":2063,"y":9208,"plane":0},{"x":2063,"y":9209,"plane":0},{"x":2063,"y":9210,"plane":0},{"x":2063,"y":9211,"plane":0},{"x":2063,"y":9212,"plane":0},{"x":2063,"y":9213,"plane":0},{"x":2063,"y":9214,"plane":0},{"x":2064,"y":9201,"plane":0},{"x":2064,"y":9202,"plane":0},{"x":2064,"y":9203,"plane":0},{"x":2064,"y":9204,"plane":0},{"x":2064,"y":9205,"plane":0},{"x":2064,"y":9206,"plane":0},{"x":2064,"y":9207,"plane":0},{"x":2064,"y":9208,"plane":0},{"x":2064,"y":9209,"plane":0},{"x":2064,"y":9210,"plane":0},{"x":2064,"y":9211,"plane":0},{"x":2064,"y":9212,"plane":0},{"x":2064,"y":9213,"plane":0},{"x":2064,"y":9214,"plane":0},{"x":2065,"y":9201,"plane":0},{"x":2065,"y":9202,"plane":0},{"x":2065,"y":9203,"plane":0},{"x":2065,"y":9204,"plane":0},{"x":2065,"y":9205,"plane":0},{"x":2065,"y":9206,"plane":0},{"x":2065,"y":9207,"plane":0},{"x":2065,"y":9208,"plane":0},{"x":2065,"y":9209,"plane":0},{"x":2065,"y":9210,"plane":0},{"x":2065,"y":9211,"plane":0},{"x":2065,"y":9212,"plane":0},{"x":2065,"y":9213,"plane":0},{"x":2065,"y":9214,"plane":0},{"x":2066,"y":9201,"plane":0},{"x":2066,"y":9202,"plane":0},{"x":2066,"y":9203,"plane":0},{"x":2066,"y":9204,"plane":0},{"x":2066,"y":9205,"plane":0},{"x":2066,"y":9206,"plane":0},{"x":2066,"y":9207,"plane":0},{"x":2066,"y":9208,"plane":0},{"x":2066,"y":9209,"plane":0},{"x":2066,"y":9210,"plane":0},{"x":2066,"y":9211,"plane":0},{"x":2066,"y":9212,"plane":0},{"x":2066,"y":9213,"plane":0},{"x":2066,"y":9214,"plane":0},{"x":2067,"y":9201,"plane":0},{"x":2067,"y":9202,"plane":0},{"x":2067,"y":9203,"plane":0},{"x":2067,"y":9204,"plane":0},{"x":2067,"y":9205,"plane":0},{"x":2067,"y":9206,"plane":0},{"x":2067,"y":9207,"plane":0},{"x":2067,"y":9208,"plane":0},{"x":2067,"y":9209,"plane":0},{"x":2067,"y":9210,"plane":0},{"x":2067,"y":9211,"plane":0},{"x":2067,"y":9212,"plane":0},{"x":2067,"y":9213,"plane":0},{"x":2067,"y":9214,"plane":0},{"x":2068,"y":9201,"plane":0},{"x":2068,"y":9202,"plane":0},{"x":2068,"y":9203,"plane":0},{"x":2068,"y":9204,"plane":0},{"x":2068,"y":9205,"plane":0},{"x":2068,"y":9206,"plane":0},{"x":2068,"y":9207,"plane":0},{"x":2068,"y":9208,"plane":0},{"x":2068,"y":9209,"plane":0},{"x":2068,"y":9210,"plane":0},{"x":2068,"y":9211,"plane":0},{"x":2068,"y":9212,"plane":0},{"x":2068,"y":9213,"plane":0},{"x":2068,"y":9214,"plane":0}],"polygons":[]}
```

## Support Development

If you find this plugin useful and would like to support its continued development:

- [Sponsor me on GitHub](https://github.com/sponsors/vahnx)
- [Support me through PayPal](https://paypal.me/twitchplaying)
- Bitcoin: `bc1qnl9nvwldzzdnlglqhvlhdm5l04rxawgkezr2ru`

Join the [vahnx Projects Discord](https://discord.gg/bn4HcQWTp) for general support, suggestions and project discussion.

Thank you for your support!
