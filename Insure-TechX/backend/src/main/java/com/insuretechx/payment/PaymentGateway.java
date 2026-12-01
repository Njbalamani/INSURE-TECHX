package com.insuretechx.payment;

import java.math.BigDecimal;

public interface PaymentGateway {

    GatewayResponse charge(String reference, BigDecimal amount, String method);

    record GatewayResponse(boolean approved, String providerReference, String message) { }
}
