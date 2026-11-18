package com.kodeshi.app;

import android.animation.*;
import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.net.*;
import android.os.*;
import android.text.*;
import android.text.style.*;
import android.util.*;
import android.view.*;
import android.view.View.*;
import android.view.animation.*;
import android.webkit.*;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.*;
import androidx.annotation.*;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import com.google.firebase.messaging.FirebaseMessaging;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout.OnRefreshListener;
import java.io.*;
import java.text.*;
import java.util.*;
import java.util.regex.*;
import com.kodeshi.app.databinding.*;
import org.json.*;

public class MainActivity extends AppCompatActivity {
	
	private MainBinding binding;

	static volatile boolean inForeground = false;
	private boolean watching = false;
	private boolean fullscreenShown = false;
	private Runnable hideFullscreen = null;
	private String bridgeJs = "";
	private String pendingOpen = null;
	private ValueCallback<Uri[]> filePathCallback;

	private final ActivityResultLauncher<Intent> fileLauncher =
		registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
			if (filePathCallback == null) return;
			Uri[] uris = null;
			if (result.getResultCode() == RESULT_OK) {
				uris = WebChromeClient.FileChooserParams.parseResult(result.getResultCode(), result.getData());
			}
			filePathCallback.onReceiveValue(uris);
			filePathCallback = null;
		});

	private final ActivityResultLauncher<String> notifPermLauncher =
		registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
			getSharedPreferences("kodeshi", Context.MODE_PRIVATE).edit().putBoolean("notif_asked", true).apply();
			if (granted) syncPushToken();
		});
	
	@Override
	protected void onCreate(Bundle _savedInstanceState) {
		super.onCreate(_savedInstanceState);
		binding = MainBinding.inflate(getLayoutInflater());
		setContentView(binding.getRoot());
		initialize(_savedInstanceState);
		initializeLogic();
		setupFirebaseAndBridge();
	}
	
	private void initialize(Bundle _savedInstanceState) {
		
		binding.webview1.setWebViewClient(new WebViewClient() {
			@Override
			public void onPageStarted(WebView _param1, String _param2, Bitmap _param3) {
				final String _url = _param2;
				
				super.onPageStarted(_param1, _param2, _param3);
			}
			
			@Override
			public void onPageFinished(WebView _param1, String _param2) {
				final String _url = _param2;
				
				super.onPageFinished(_param1, _param2);
			}
		});
	}
	
	private void initializeLogic() {
		final WebView myWebView =
		(WebView) findViewById(R.id.webview1);
		
		final SwipeRefreshLayout myRefresh =
		(SwipeRefreshLayout) findViewById(R.id.swiperefreshlayout1);
		
		
		/* =========================
   WEBVIEW SETTINGS
   ========================= */
		
		myWebView.getSettings().setJavaScriptEnabled(true);
		myWebView.getSettings().setDomStorageEnabled(true);
		myWebView.getSettings().setDatabaseEnabled(true);
		
		myWebView.getSettings().setSupportMultipleWindows(false);
		myWebView.getSettings().setJavaScriptCanOpenWindowsAutomatically(false);
		myWebView.getSettings().setMediaPlaybackRequiresUserGesture(false);
		myWebView.getSettings().setUserAgentString(myWebView.getSettings().getUserAgentString() + " KodeshiApp/1.0 KodeshiBuild/" + kdsBuild());
		CookieManager.getInstance().setAcceptCookie(true);
		CookieManager.getInstance().setAcceptThirdPartyCookies(myWebView, true);
		myWebView.addJavascriptInterface(new KodeshiBridge(), "KodeshiNative");
		myWebView.setDownloadListener((dlUrl, dlUa, dlCd, dlMime, dlLen) -> {
			try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(dlUrl))); } catch (Exception ignored) {}
		});
		
		
		/* =========================
   FULL SCREEN LAYOUT
   ========================= */
		
		myRefresh.setPadding(0, 0, 0, 0);
		myWebView.setPadding(0, 0, 0, 0);
		
		ViewGroup.LayoutParams refreshParams =
		myRefresh.getLayoutParams();
		
		refreshParams.width =
		ViewGroup.LayoutParams.MATCH_PARENT;
		
		refreshParams.height =
		ViewGroup.LayoutParams.MATCH_PARENT;
		
		myRefresh.setLayoutParams(refreshParams);
		
		ViewGroup.LayoutParams webParams =
		myWebView.getLayoutParams();
		
		webParams.width =
		ViewGroup.LayoutParams.MATCH_PARENT;
		
		webParams.height =
		ViewGroup.LayoutParams.MATCH_PARENT;
		
		myWebView.setLayoutParams(webParams);
		
		
		/* =========================
   ACTIVITY
   ========================= */
		
		final android.app.Activity activity = this;
		
		
		/* =========================
   FULLSCREEN VIDEO
   ========================= */
		
		myWebView.setWebChromeClient(new WebChromeClient() {
			
			private View customView;
			private WebChromeClient.CustomViewCallback customViewCallback;
			
			@Override
			public void onShowCustomView(
			View view,
			WebChromeClient.CustomViewCallback callback) {
				
				if (customView != null) {
					callback.onCustomViewHidden();
					return;
				}
				
				customView = view;
				customViewCallback = callback;
				fullscreenShown = true;
				hideFullscreen = () -> onHideCustomView();
				updateKeepAwake();
				
				myRefresh.setVisibility(View.GONE);
				
				android.view.ViewGroup decor =
				(android.view.ViewGroup) activity
				.getWindow()
				.getDecorView();
				
				decor.addView(
				customView,
				new android.view.ViewGroup.LayoutParams(
				android.view.ViewGroup.LayoutParams.MATCH_PARENT,
				android.view.ViewGroup.LayoutParams.MATCH_PARENT
				)
				);
				
				activity.setRequestedOrientation(
				android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
				);
				
				activity.getWindow().getDecorView().setSystemUiVisibility(
				View.SYSTEM_UI_FLAG_FULLSCREEN
				| View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
				| View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
				| View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
				| View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
				| View.SYSTEM_UI_FLAG_LAYOUT_STABLE
				);
			}
			
			
			@Override
			public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> callback, WebChromeClient.FileChooserParams params) {
				if (filePathCallback != null) filePathCallback.onReceiveValue(null);
				filePathCallback = callback;
				try {
					fileLauncher.launch(params.createIntent());
				} catch (Exception e) {
					filePathCallback = null;
					return false;
				}
				return true;
			}
			
			@Override
			public void onHideCustomView() {
				
				if (customView == null) {
					return;
				}
				
				android.view.ViewGroup decor =
				(android.view.ViewGroup) activity
				.getWindow()
				.getDecorView();
				
				decor.removeView(customView);
				
				customView = null;
				fullscreenShown = false;
				updateKeepAwake();
				
				if (customViewCallback != null) {
					customViewCallback.onCustomViewHidden();
					customViewCallback = null;
				}
				
				myRefresh.setVisibility(View.VISIBLE);
				
				activity.setRequestedOrientation(
				android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
				);
				
				activity.getWindow().getDecorView().setSystemUiVisibility(
				View.SYSTEM_UI_FLAG_LAYOUT_STABLE
				);
			}
		});
		
		
		/* =========================
   WEBVIEW CLIENT
   ========================= */
		
		myWebView.setWebViewClient(new WebViewClient() {
			
			@Override
			public boolean shouldOverrideUrlLoading(
			WebView view,
			WebResourceRequest request) {
				
				String url =
				request.getUrl().toString();
				
				String scheme =
				request.getUrl().getScheme();
				
				
				// Block Android app links
				if (scheme != null &&
				!scheme.equals("http") &&
				!scheme.equals("https")) {
					
					return true;
				}
				
				
				// Allow Kodeshi
				if (url.startsWith(
				"https://kodeshi.xyz")) {
					
					return false;
				}
				
				
				// Allow Linksterr
				if (url.startsWith(
				"https://linksterr.com/")) {
					
					return false;
				}
				
				
				// Block other websites
				return true;
			}
			
			
			@Override
			public boolean shouldOverrideUrlLoading(
			WebView view,
			String url) {
				
				if (url == null) {
					return true;
				}
				
				
				// Block non-web links
				if (!url.startsWith("http://") &&
				!url.startsWith("https://")) {
					
					return true;
				}
				
				
				// Allow Kodeshi
				if (url.startsWith(
				"https://kodeshi.xyz")) {
					
					return false;
				}
				
				
				// Allow Linksterr
				if (url.startsWith(
				"https://linksterr.com/")) {
					
					return false;
				}
				
				
				// Block other websites
				return true;
			}
			
			
			@Override
			public void onPageFinished(
			WebView view,
			String url) {
				
				super.onPageFinished(view, url);
				
				// Stop refresh spinner
				myRefresh.setRefreshing(false);
				
				CookieManager.getInstance().flush();
				try {
					String h = Uri.parse(url).getHost();
					if (h != null && h.endsWith("kodeshi.xyz")) {
						myWebView.evaluateJavascript(bridgeJs, null);
						runPendingOpen();
					}
				} catch (Exception ignored) {
				}
				
				
				/* =========================
           WEBSITE SCROLL DETECTION
           ========================= */
				
				myWebView.evaluateJavascript(
				
				"(function(){"
				
				// Initial state
				+ "window.__kodeshiAtTop=true;"
				
				// Function that checks whether the page
				// and internal scroll containers are at top
				+ "window.__checkKodeshiTop=function(){"
				
				+ "var top=true;"
				
				// Normal page scroll
				+ "if(window.scrollY>0){"
				+ "top=false;"
				+ "}"
				
				+ "if(document.documentElement.scrollTop>0){"
				+ "top=false;"
				+ "}"
				
				+ "if(document.body.scrollTop>0){"
				+ "top=false;"
				+ "}"
				
				
				// Check internal scrolling elements
				+ "var els=document.querySelectorAll('*');"
				
				+ "for(var i=0;i<els.length;i++){"
				
				+ "var e=els[i];"
				
				+ "if(e.scrollTop>0){"
				+ "top=false;"
				+ "break;"
				+ "}"
				
				+ "}"
				
				+ "window.__kodeshiAtTop=top;"
				
				+ "};"
				
				
				// Listen to all scrolling
				+ "window.addEventListener("
				+ "'scroll',"
				+ "window.__checkKodeshiTop,"
				+ "true"
				+ ");"
				
				
				+ "document.addEventListener("
				+ "'scroll',"
				+ "window.__checkKodeshiTop,"
				+ "true"
				+ ");"
				
				
				// Check repeatedly
				+ "setInterval("
				+ "window.__checkKodeshiTop,"
				+ "100"
				+ ");"
				
				
				// Initial check
				+ "window.__checkKodeshiTop();"
				
				+ "})()",
				
				null
				);
			}
		});
		
		
		/* =========================
   PULL TO REFRESH
   ========================= */
		
		myRefresh.setEnabled(false);
		
		myRefresh.setOnRefreshListener(
		new SwipeRefreshLayout.OnRefreshListener() {
			
			@Override
			public void onRefresh() {
				
				myWebView.evaluateJavascript(
				
				"(function(){"
				+ "return window.__kodeshiAtTop === true;"
				+ "})()",
				
				new android.webkit.ValueCallback<String>() {
					
					@Override
					public void onReceiveValue(
					String value) {
						
						if ("true".equals(value)) {
							
							// At top → refresh
							myWebView.reload();
							
						} else {
							
							// Not at top → cancel
							myRefresh.setRefreshing(false);
						}
					}
				}
				);
			}
		}
		);
		
		
		/* =========================
   ENABLE/DISABLE REFRESH
   ========================= */
		
		myWebView.setOnTouchListener(
		new View.OnTouchListener() {
			
			@Override
			public boolean onTouch(
			View v,
			android.view.MotionEvent event) {
				
				if (event.getAction() ==
				android.view.MotionEvent.ACTION_DOWN ||
				event.getAction() ==
				android.view.MotionEvent.ACTION_MOVE) {
					
					myWebView.evaluateJavascript(
					
					"(function(){"
					+ "return window.__kodeshiAtTop === true;"
					+ "})()",
					
					new android.webkit.ValueCallback<String>() {
						
						@Override
						public void onReceiveValue(
						String value) {
							
							myRefresh.setEnabled(
							"true".equals(value)
							);
						}
					}
					);
				}
				
				return false;
			}
		}
		);
		
		
		/* =========================
   LOAD WEBSITE
   ========================= */
		
		myWebView.loadUrl(
		"https://kodeshi.xyz"
		);
	}

	/* ===== Firebase notifications, screen-on, share (added) ===== */

	private void setupFirebaseAndBridge() {
		bridgeJs = readAsset("bridge.js");
		Notifier.ensureChannel(this);

		getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
			@Override
			public void handleOnBackPressed() {
				if (fullscreenShown && hideFullscreen != null) {
					hideFullscreen.run();
				} else if (binding.webview1.canGoBack()) {
					binding.webview1.goBack();
				} else {
					moveTaskToBack(true);
				}
			}
		});

		handleIntent(getIntent());

		ensureNotificationPermission();
	}

	private boolean notifAskedThisSession = false;

	/** Android always shows its own Allow popup (an app cannot skip it). Ask on open and after login; if it was blocked, open the settings page. */
	private void ensureNotificationPermission() {
		if (notifAskedThisSession) return;
		if (androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()) return;
		notifAskedThisSession = true;
		SharedPreferences sp = getSharedPreferences("kodeshi", Context.MODE_PRIVATE);
		final String perm = "android.permission.POST_NOTIFICATIONS";
		boolean asked = sp.getBoolean("notif_asked", false);
		if (Build.VERSION.SDK_INT >= 33 && (!asked || shouldShowRequestPermissionRationale(perm))) {
			notifPermLauncher.launch(perm);
			return;
		}
		new android.app.AlertDialog.Builder(this)
			.setTitle("Turn on notifications")
			.setMessage("Allow notifications so you get messages, orders and alerts on your phone, even when the app is closed.")
			.setPositiveButton("Open settings", (d, w) -> {
				try {
					Intent i = new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
					i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
					startActivity(i);
				} catch (Exception ignored) {}
			})
			.setNegativeButton("Later", null)
			.show();
	}

	private int kdsBuild() {
		try {
			return (int) androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(getPackageManager().getPackageInfo(getPackageName(), 0));
		} catch (Exception e) {
			return 0;
		}
	}

	@Override
	protected void onNewIntent(Intent intent) {
		super.onNewIntent(intent);
		setIntent(intent);
		handleIntent(intent);
	}

	private void handleIntent(Intent intent) {
		if (intent == null) return;
		String open = intent.getStringExtra(Notifier.EXTRA_OPEN);
		if (open != null && !open.isEmpty()) {
			pendingOpen = open;
			intent.removeExtra(Notifier.EXTRA_OPEN);
			runPendingOpen();
		}
	}

	/** Opens the Alerts page once the user is logged in. */
	private void runPendingOpen() {
		if (pendingOpen == null) return;
		String view = JSONObject.quote(pendingOpen);
		pendingOpen = null;
		binding.webview1.evaluateJavascript(
			"(function(){var n=0;(function go(){try{if(typeof currentUser!=='undefined'&&currentUser&&typeof navigate==='function'){navigate("
			+ view + ");return;}}catch(e){}if(++n<30)setTimeout(go,500);})();})();", null);
	}

	@Override
	protected void onResume() {
		super.onResume();
		inForeground = true;
		SharedPreferences sp = getSharedPreferences("kodeshi", Context.MODE_PRIVATE);
		if (sp.getBoolean("token_dirty", false)) {
			sp.edit().putBoolean("token_dirty", false).apply();
			syncPushToken();
		}
		updateKeepAwake();
	}

	@Override
	protected void onPause() {
		inForeground = false;
		CookieManager.getInstance().flush();
		super.onPause();
	}

	private void updateKeepAwake() {
		runOnUiThread(() -> {
			if (watching || fullscreenShown) {
				getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
			} else {
				getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
			}
		});
	}

	/** Re-sends the Firebase token if the site has a logged-in user. */
	private void syncPushToken() {
		runOnUiThread(() -> binding.webview1.evaluateJavascript(
			"(function(){try{if(typeof window.getKodeshiUserId==='function'&&window.getKodeshiUserId())"
			+ "KodeshiNative.requestToken();}catch(e){}})();", null));
	}

	private void fetchToken(final boolean unregister) {
		FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
			if (!task.isSuccessful() || task.getResult() == null) return;
			final String call = unregister ? "__kodeshiUnregister" : "__kodeshiRegister";
			final String js = "window." + call + "&&window." + call + "(" + JSONObject.quote(task.getResult()) + ")";
			runOnUiThread(() -> binding.webview1.evaluateJavascript(js, null));
		});
	}

	private String readAsset(String name) {
		try (InputStream in = getAssets().open(name)) {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buf = new byte[4096];
			int n;
			while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
			return out.toString("UTF-8");
		} catch (Exception e) {
			return "";
		}
	}

	private class KodeshiBridge {
		@JavascriptInterface
		public void setKeepAwake(boolean on) {
			watching = on;
			updateKeepAwake();
		}

		@JavascriptInterface
		public void requestToken() {
			runOnUiThread(() -> ensureNotificationPermission());
			fetchToken(false);
		}

		@JavascriptInterface
		public void onLoggedOut() {
			fetchToken(true);
		}

		@JavascriptInterface
		public void share(final String title, final String text) {
			runOnUiThread(() -> {
				try {
					Intent i = new Intent(Intent.ACTION_SEND);
					i.setType("text/plain");
					i.putExtra(Intent.EXTRA_SUBJECT, title);
					i.putExtra(Intent.EXTRA_TEXT, text);
					startActivity(Intent.createChooser(i, title));
				} catch (Exception ignored) {
				}
			});
		}
	}

}
