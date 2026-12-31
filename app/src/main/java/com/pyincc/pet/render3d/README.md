# Local WebView renderer — 0.1.25

`WebViewPet` replaces SceneView/Filament in Home and the outside Pet overlay. Compose still draws the room art and controls. The adapter loads bundled model-viewer 4.2.0 and `pets/<name>/model.glb` (`pet1`, the orange cat, default on Home since Bước 2, with skins; `kitty`, the pink-bow cat; see `PetModels.kt`) through WebViewAssetLoader. Home's camera orbit/target is fixed at initialization; changing voice or body clips does not refit or reload the model. Native domain policies select semantic actions and intro/hold clips. `PetPresentationClock` counts foreground, model-ready time only.

`webpet/playback.js` presents one body and one independent jaw layer through public model-viewer APIs. A new action version can restart a clip; a mouth-only update does not restart the body. User rotation/zoom is retained by the existing WebView DOM. Extra autonomous floor wandering from the old renderer is disabled so it cannot compete with domain actions. Pet's authored Walk and all other clips remain in the GLB.

Lifecycle: Home requires RESUMED; the explicitly enabled outside overlay uses its service's STARTED lifecycle. Stop/pause is scoped to this WebView (no global pauseTimers). Failures/timeouts release the renderer, reject late readiness and offer retry. External navigation/requests, file/content access, popup windows and JavaScript microphone access are not enabled. The bridge exposes only ready/failure and mesh tap/long press.

No runtime internet is required by this renderer. This does not promise that an Android device's SpeechRecognizer supports offline Vietnamese; Android owns mic/recognition/TTS. Missing local speech capabilities still leave text/touch available. An installed, compatible Android System WebView with WebGL2 is required. All JS/GLB resources and notices are bundled.

Desktop browser evidence proves local WebGL loading and API behavior in that browser. Android performance, voice latency and overlay behavior require separate device evidence for this specific APK.
