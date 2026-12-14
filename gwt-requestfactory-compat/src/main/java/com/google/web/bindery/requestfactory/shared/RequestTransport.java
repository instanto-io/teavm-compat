package com.google.web.bindery.requestfactory.shared;

public interface RequestTransport {
  interface TransportReceiver {
    void onTransportSuccess(String payload);

    void onTransportFailure(ServerFailure failure);
  }

  void send(String payload, TransportReceiver receiver);
}
