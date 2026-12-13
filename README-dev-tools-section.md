### Developer tools (in-app prey control)
Debug builds, including the APK built by the GitHub workflow, show a **DEVELOPER TOOLS** card at the
bottom of the radar screen. Tap **Show** to open it. A release build hides it.

* **Set prey coordinates:** type a latitude and longitude, or paste a pair copied from Google Maps
  (`12.971599, 77.594566`) into the latitude box and leave longitude empty, then tap **Apply**.
  **Reset default** goes back to the coordinate hardcoded in `Prey.kt`.
* **Place prey near me:** choose a direction (N, NE, E, ...), then tap a distance chip. The prey is dropped that far
  from your current position, so every zone can be tested while standing still:

  | Chip | Zone |
  |---|---|
  | 20 m, 80 m | Hot |
  | 150 m, 300 m, 450 m | Warm |
  | 700 m, 1500 m | Cold |

  Placing the prey "N" of you and then turning the phone is the quickest compass test. Chips need a GPS fix first.
* The prey position is saved on the phone, so it survives restarts. The radar and zone banner update at once;
  the notification text updates on the next GPS fix (about 3 s).
* The "near me" distance is measured from your smoothed position, so it can drift a few metres as you move.

