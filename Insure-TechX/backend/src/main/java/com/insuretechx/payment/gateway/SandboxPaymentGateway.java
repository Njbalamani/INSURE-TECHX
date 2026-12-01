package com.insuretechx.payment.gateway;

import com.insuretechx.payment.PaymentGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.UUID;

@Component
public class SandboxPaymentGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(SandboxPaymentGateway.class);

    @Override
    public GatewayResponse charge(String reference, BigDecimal amount, String method) {
        String providerReference = "SBX-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        log.info("SANDBOX payment simulation approved: reference={}, amount={}, providerReference={}",
                reference, amount, providerReference);
        return new GatewayResponse(true, providerReference,
                "Sandbox simulation only. No bank transfer or real payment was performed.");
    }
}
