package com.android.insecurebankv2;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.view.Menu;
import android.view.MenuItem;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.FileReader;
import android.text.TextUtils;

import com.marcohc.toasteroid.Toasteroid;

import java.io.File;

/*
The page that allows the user to view transaction history for the logged in user
@author Dinesh Shetty
*/
public class ViewStatement extends Activity {
	String uname;
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_view_statement);

		Intent intent = getIntent();
		uname = intent.getStringExtra("uname");

		if (uname == null || uname.isEmpty()) {
			finish();
			return;
		}

		String FILENAME = "Statements_" + uname + ".enc";
		File fileToCheck = new File(getFilesDir(), FILENAME);

		if (fileToCheck.exists()) {
			WebView mWebView = (WebView) findViewById(R.id.webView1);

			CryptoClass crypto = new CryptoClass();
			StringBuilder statement = new StringBuilder();

			try (BufferedReader reader =
					new BufferedReader(new FileReader(fileToCheck))) {

				String line;

				while ((line = reader.readLine()) != null) {
					String decryptedStatus = crypto.aesDeccryptedString(line);

					statement.append(
						TextUtils.htmlEncode(decryptedStatus)
					);
					statement.append("<br>");
				}

				mWebView.getSettings().setJavaScriptEnabled(false);
				mWebView.getSettings().setAllowFileAccess(false);
				mWebView.getSettings().setAllowContentAccess(false);
				mWebView.getSettings().setSaveFormData(false);
				mWebView.getSettings().setBuiltInZoomControls(true);

				mWebView.loadDataWithBaseURL(
						null,
						statement.toString(),
						"text/html",
						"UTF-8",
						null
				);

			} catch (Exception e) {
				Toast.makeText(this,
						"Failed to load statement",
						Toast.LENGTH_SHORT).show();
			}

		} else {
			Toast.makeText(this,
					"Statement does not Exist!!",
					Toast.LENGTH_SHORT).show();

			finish();
		}
	}
	
	// Added for handling menu operations
	@Override
	public boolean onCreateOptionsMenu(Menu menu) {

		// Inflate the menu; this adds items to the action bar if it is present.
		getMenuInflater().inflate(R.menu.main, menu);
		return true;
	}

	// Added for handling menu operations
	@Override
	public boolean onOptionsItemSelected(MenuItem item) {
		int id = item.getItemId();
		if (id == R.id.action_settings) {
			callPreferences();
			return true;
		} else if (id == R.id.action_exit) {
			Intent i = new Intent(getBaseContext(), LoginActivity.class);
			i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
			startActivity(i);
			return true;
		}
		return super.onOptionsItemSelected(item);
	}

	public void callPreferences() {
		// TODO Auto-generated method stub
		Intent i = new Intent(this, FilePrefActivity.class);
		startActivity(i);
	}
}