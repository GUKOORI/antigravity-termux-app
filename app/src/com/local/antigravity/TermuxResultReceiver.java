package com.local.antigravity;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

public class TermuxResultReceiver extends BroadcastReceiver {
    public static final String ACTION_TERMUX_RESULT = "com.local.antigravity.ACTION_TERMUX_RESULT";
    public static final String EXTRA_REQUEST_ID = "request_id";

    // Constants from termux-app TermuxConstants.java
    private static final String EXTRA_PLUGIN_RESULT_BUNDLE = "result";
    private static final String EXTRA_STDOUT = "stdout";
    private static final String EXTRA_STDERR = "stderr";
    private static final String EXTRA_EXIT_CODE = "exitCode";
    private static final String EXTRA_ERRMSG = "errmsg";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        int requestId = intent.getIntExtra(EXTRA_REQUEST_ID, -1);
        Bundle resultBundle = intent.getBundleExtra(EXTRA_PLUGIN_RESULT_BUNDLE);
        String stdout = "";
        String stderr = "";
        int exitCode = -1;
        String errmsg = "";
        if (resultBundle != null) {
            String sOut = resultBundle.getString(EXTRA_STDOUT);
            String sErr = resultBundle.getString(EXTRA_STDERR);
            String eMsg = resultBundle.getString(EXTRA_ERRMSG);
            if (sOut != null) stdout = sOut;
            if (sErr != null) stderr = sErr;
            if (eMsg != null) errmsg = eMsg;
            exitCode = resultBundle.getInt(EXTRA_EXIT_CODE, -1);
        }
        MainActivity.dispatchTermuxResult(requestId, stdout, stderr, exitCode, errmsg);
    }
}
