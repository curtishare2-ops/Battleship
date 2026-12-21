package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.game.Coordinate
import com.example.game.Orientation
import com.example.game.PlacedShip
import com.example.game.ShipType
import com.example.game.ShotRecord
import com.example.ui.theme.AbyssalNavy
import com.example.ui.theme.CrispFoam
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.SonarSlate
import com.example.ui.theme.SteelMist
import com.example.ui.theme.TorpedoCoral
import org.json.JSONArray
import org.json.JSONObject

class Battleship3DController {
  internal var webView: WebView? = null

  fun setCameraMode(mode: String) {
    val safeMode = when (mode) {
      "setup", "enemy", "player", "overview" -> mode
      else -> "overview"
    }
    webView?.post {
      webView?.evaluateJavascript(
        "window.Battleship3D && window.Battleship3D.setCameraMode('$safeMode');",
        null,
      )
    }
  }

  fun rotateSelected() {
    webView?.post {
      webView?.evaluateJavascript(
        "window.Battleship3D && window.Battleship3D.rotateSelected();",
        null,
      )
    }
  }

  fun setMuted(muted: Boolean) {
    webView?.post {
      webView?.evaluateJavascript(
        "window.Battleship3D && window.Battleship3D.setMuted($muted);",
        null,
      )
    }
  }

  fun toggleMute() {
    webView?.post {
      webView?.evaluateJavascript(
        "window.Battleship3D && window.Battleship3D.toggleMute();",
        null,
      )
    }
  }

  internal fun pushState(json: String) {
    val quoted = JSONObject.quote(json)
    webView?.post {
      webView?.evaluateJavascript(
        "window.Battleship3D && window.Battleship3D.setState($quoted);",
        null,
      )
    }
  }
}

@Composable
fun rememberBattleship3DController(): Battleship3DController {
  return remember { Battleship3DController() }
}

fun buildBattleship3DStateJson(
  isSetup: Boolean,
  isInteractiveEnemy: Boolean,
  phase: String,
  selectedShipType: ShipType,
  orientation: Orientation,
  playerShips: List<PlacedShip>,
  enemyShips: List<PlacedShip>,
  playerShots: List<ShotRecord>,
  enemyShots: List<ShotRecord>,
  enemySunkShips: List<PlacedShip>,
  playerSunkShips: List<PlacedShip>,
): String {
  val root = JSONObject()
  root.put("isSetup", isSetup)
  root.put("isInteractiveEnemy", isInteractiveEnemy)
  root.put("phase", phase)
  root.put("selectedShipType", selectedShipType.name)
  root.put("orientation", orientation.name)
  root.put("playerShips", playerShips.shipsToJsonArray())
  root.put("enemyShips", enemyShips.shipsToJsonArray())
  root.put("playerShots", playerShots.shotsToJsonArray())
  root.put("enemyShots", enemyShots.shotsToJsonArray())
  root.put("enemySunkShips", enemySunkShips.shipsToJsonArray())
  root.put("playerSunkShips", playerSunkShips.shipsToJsonArray())
  return root.toString()
}

private fun List<PlacedShip>.shipsToJsonArray(): JSONArray {
  val arr = JSONArray()
  for (ship in this) {
    arr.put(
      JSONObject().apply {
        put("type", ship.type.name)
        put("startRow", ship.startRow)
        put("startCol", ship.startCol)
        put("orientation", ship.orientation.name)
      },
    )
  }
  return arr
}

private fun List<ShotRecord>.shotsToJsonArray(): JSONArray {
  val arr = JSONArray()
  for (shot in this) {
    arr.put(
      JSONObject().apply {
        put("row", shot.coordinate.row)
        put("col", shot.coordinate.col)
        put("outcome", shot.outcome.name.lowercase())
      },
    )
  }
  return arr
}

private fun parseShipsFromJson(rawJson: String): List<PlacedShip>? {
  return try {
    val arr = JSONArray(rawJson)
    val result = mutableListOf<PlacedShip>()
    for (i in 0 until arr.length()) {
      val obj = arr.getJSONObject(i)
      val typeName = obj.optString("type")
      val type = ShipType.entries.firstOrNull { it.name == typeName } ?: return null
      val row = obj.optInt("startRow", -1)
      val col = obj.optInt("startCol", -1)
      val orientName = obj.optString("orientation")
      val orientation = when (orientName) {
        "HORIZONTAL" -> Orientation.HORIZONTAL
        "VERTICAL" -> Orientation.VERTICAL
        else -> return null
      }
      result.add(PlacedShip(type, row, col, orientation))
    }
    result
  } catch (t: Throwable) {
    Log.w("Battleship3D", "Failed to parse ships JSON from WebView", t)
    null
  }
}

private class BattleshipAndroidBridge(
  private val onReadyCallback: () -> Unit,
  private val onFleetChangedCallback: (List<PlacedShip>) -> Unit,
  private val onCellFiredCallback: (Coordinate) -> Unit,
  private val onShipSelectedCallback: (ShipType) -> Unit,
  private val onPlacementBlockedCallback: (String) -> Unit,
  private val onOrientationChangedCallback: (Orientation) -> Unit,
  private val onLoadErrorCallback: (String) -> Unit,
  private val onMuteChangedCallback: (Boolean) -> Unit = {},
) {
  private val mainHandler = Handler(Looper.getMainLooper())

  @JavascriptInterface
  fun onReady() {
    mainHandler.post { onReadyCallback() }
  }

  @JavascriptInterface
  fun onFleetChanged(shipsJson: String) {
    val parsed = parseShipsFromJson(shipsJson) ?: return
    mainHandler.post { onFleetChangedCallback(parsed) }
  }

  @JavascriptInterface
  fun onCellFired(row: Int, col: Int) {
    if (row !in 0 until Coordinate.GRID_SIZE || col !in 0 until Coordinate.GRID_SIZE) return
    mainHandler.post { onCellFiredCallback(Coordinate(row, col)) }
  }

  @JavascriptInterface
  fun onShipSelected(shipTypeName: String) {
    val type = ShipType.entries.firstOrNull { it.name == shipTypeName } ?: return
    mainHandler.post { onShipSelectedCallback(type) }
  }

  @JavascriptInterface
  fun onPlacementBlocked(message: String) {
    mainHandler.post { onPlacementBlockedCallback(message) }
  }

  @JavascriptInterface
  fun onOrientationChanged(orientationName: String) {
    val orientation = when (orientationName) {
      "HORIZONTAL" -> Orientation.HORIZONTAL
      "VERTICAL" -> Orientation.VERTICAL
      else -> return
    }
    mainHandler.post { onOrientationChangedCallback(orientation) }
  }

  @JavascriptInterface
  fun onLoadError(message: String) {
    mainHandler.post { onLoadErrorCallback(message) }
  }

  @JavascriptInterface
  fun onMuteChanged(muted: Boolean) {
    mainHandler.post { onMuteChangedCallback(muted) }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Battleship3DCanvas(
  stateJson: String,
  controller: Battleship3DController,
  onFleetChanged: (List<PlacedShip>) -> Unit,
  onCellFired: (Coordinate) -> Unit,
  onShipSelected: (ShipType) -> Unit,
  onPlacementBlocked: (String) -> Unit,
  onOrientationChanged: (Orientation) -> Unit,
  onSwitchTo2D: (() -> Unit)? = null,
  onMuteChanged: ((Boolean) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val currentStateJson by rememberUpdatedState(stateJson)
  val currentOnFleetChanged by rememberUpdatedState(onFleetChanged)
  val currentOnCellFired by rememberUpdatedState(onCellFired)
  val currentOnShipSelected by rememberUpdatedState(onShipSelected)
  val currentOnPlacementBlocked by rememberUpdatedState(onPlacementBlocked)
  val currentOnOrientationChanged by rememberUpdatedState(onOrientationChanged)
  val currentOnMuteChanged by rememberUpdatedState(onMuteChanged)

  var isReady by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var reloadKey by remember { mutableIntStateOf(0) }

  val htmlContent = remember(context) {
    try {
      context.assets.open("battleship3d.html").bufferedReader().use { it.readText() }
    } catch (t: Throwable) {
      Log.e("Battleship3D", "Failed to read battleship3d.html asset", t)
      ""
    }
  }

  LaunchedEffect(stateJson, isReady, reloadKey) {
    if (isReady && errorMessage == null) {
      controller.pushState(stateJson)
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    if (htmlContent.isEmpty() || errorMessage != null) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = SonarSlate,
          border = BorderStroke(1.dp, TorpedoCoral.copy(alpha = 0.5f)),
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.WifiOff,
              contentDescription = null,
              tint = TorpedoCoral,
              modifier = Modifier.size(40.dp),
            )
            Text(
              text = "3D Battlefield Unavailable",
              style = MaterialTheme.typography.titleLarge,
              color = CrispFoam,
              textAlign = TextAlign.Center,
            )
            Text(
              text = errorMessage ?: "Unable to load 3D tactical graphics.",
              style = MaterialTheme.typography.bodyMedium,
              color = SteelMist,
              textAlign = TextAlign.Center,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = {
                  errorMessage = null
                  isReady = false
                  reloadKey++
                },
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("retry_3d_button"),
                colors = ButtonDefaults.buttonColors(
                  containerColor = RadarCyan,
                  contentColor = AbyssalNavy,
                ),
              ) {
                Icon(
                  imageVector = Icons.Filled.Refresh,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Retry 3D",
                  modifier = Modifier.padding(start = 6.dp),
                )
              }
              if (onSwitchTo2D != null) {
                OutlinedButton(
                  onClick = onSwitchTo2D,
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("fallback_2d_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.GridOn,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "2D Grid",
                    modifier = Modifier.padding(start = 6.dp),
                  )
                }
              }
            }
          }
        }
      }
    } else {
      val webViewHolder = remember(reloadKey) {
        WebView(context).apply {
          layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
          setBackgroundColor(Color.parseColor("#27384D"))
          setLayerType(View.LAYER_TYPE_HARDWARE, null)
          isVerticalScrollBarEnabled = false
          isHorizontalScrollBarEnabled = false
          overScrollMode = View.OVER_SCROLL_NEVER

          settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            allowFileAccess = false
            allowContentAccess = false
            mediaPlaybackRequiresUserGesture = false
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
          }

          webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
              if (consoleMessage != null && consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                Log.w("Battleship3DJS", "${consoleMessage.message()} (${consoleMessage.lineNumber()})")
              }
              return true
            }
          }

          webViewClient = object : WebViewClient() {
            override fun onReceivedError(
              view: WebView?,
              request: WebResourceRequest?,
              error: WebResourceError?,
            ) {
              if (request?.isForMainFrame == true) {
                errorMessage = error?.description?.toString() ?: "Failed to load 3D battlefield."
              }
            }
          }

          addJavascriptInterface(
            BattleshipAndroidBridge(
              onReadyCallback = {
                isReady = true
                controller.pushState(currentStateJson)
              },
              onFleetChangedCallback = { ships -> currentOnFleetChanged(ships) },
              onCellFiredCallback = { coord -> currentOnCellFired(coord) },
              onShipSelectedCallback = { shipType -> currentOnShipSelected(shipType) },
              onPlacementBlockedCallback = { msg -> currentOnPlacementBlocked(msg) },
              onOrientationChangedCallback = { orient -> currentOnOrientationChanged(orient) },
              onLoadErrorCallback = { msg -> errorMessage = msg },
              onMuteChangedCallback = { muted -> currentOnMuteChanged?.invoke(muted) },
            ),
            "AndroidBridge",
          )

          loadDataWithBaseURL(
            "https://appassets.androidplatform.net/",
            htmlContent,
            "text/html",
            "UTF-8",
            null,
          )
        }
      }

      DisposableEffect(webViewHolder) {
        controller.webView = webViewHolder
        onDispose {
          if (controller.webView === webViewHolder) {
            controller.webView = null
          }
          webViewHolder.removeJavascriptInterface("AndroidBridge")
          webViewHolder.stopLoading()
          webViewHolder.destroy()
        }
      }

      AndroidView(
        factory = { webViewHolder },
        modifier = Modifier
          .fillMaxSize()
          .testTag("battleship_3d_webview"),
      )
    }
  }
}
