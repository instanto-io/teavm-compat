package com.instanto.requestfactory.teavm;

import elemental2.dom.XMLHttpRequest;
import io.instanto.requestfactory.client.RfTransport;

/** Synchronous XHR transport used by the TeaVM browser tests. */
public final class SyncXhrTransport implements RfTransport {

  @Override
  public void send(String url, String payload, Callback callback) {
    XMLHttpRequest xhr = new XMLHttpRequest();
    xhr.open("POST", url, false);
    xhr.setRequestHeader("Content-Type", "application/json; charset=utf-8");
    xhr.send(payload);
    if (xhr.status >= 200 && xhr.status < 300) {
      callback.onSuccess(xhr.responseText);
    } else {
      callback.onFailure(new IllegalStateException("HTTP " + xhr.status));
    }
  }
}
