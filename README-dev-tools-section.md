### Developer tools (in-app prey control)

Added later for smoother testing experience

This section allows us to change the location of the prey to test the finding feature.

Debug builds, including the APK built by the GitHub workflow, show a **DEVELOPER TOOLS** card at the
bottom of the radar screen. Tap **Show** to open it. A release build hides it.

* **Set prey coordinates:** type a latitude and longitude, or paste a pair copied from Google Maps
  (`12.971599, 77.594566`) into the latitude box and leave longitude empty, then tap **Apply**.
  **Reset default** goes back to the coordinate hardcoded in `Prey.kt`.
* **Place prey near me:** choose a direction (N, NE, E, ...), then tap a distance chip. The prey is dropped that far
  from your current position, so every zone can be tested while standing still:


 * Hot, Warm or Cold assigned depending on the distance from prey.

  Hot:0m-100m
  Warm:100m-500m
  Cold:500m+
  (assumed for a small campus setting).
  
  Placing the prey "N" of you and then turning the phone is the quickest compass test. Chips need a GPS fix first.
* The prey position is saved on the phone, so it survives restarts. 
* The "near me" distance is measured from your smoothed position, so it can drift a few metres as you move.

