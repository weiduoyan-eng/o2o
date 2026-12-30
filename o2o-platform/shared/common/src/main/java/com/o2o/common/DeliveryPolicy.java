package com.o2o.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Elapsed seconds are measured from dispatch, never from the last tip or provider update. */
@Component
public record DeliveryPolicy(
        @Value("${o2o.delivery.escalation.warehouse-seconds:180}") long warehouse,
        @Value("${o2o.delivery.escalation.rider-seconds:180}") long rider,
        @Value("${o2o.delivery.escalation.switch-seconds:360}") long backup,
        @Value("${o2o.delivery.escalation.alert-seconds:1800}") long alert,
        @Value("${o2o.delivery.escalation.voice-call-enabled:true}") boolean voiceEnabled) {

    public DeliveryPolicy {
        if (warehouse <= 0 || rider <= 0 || backup <= rider || alert <= 0)
            throw new IllegalArgumentException("Invalid delivery escalation thresholds");
    }

    public List<String> due(long age, boolean waiting, boolean primary, Set<String> done) {
        var actions = new ArrayList<String>();
        if (waiting) {
            if (age >= warehouse && voiceEnabled) actions.add("VOICE_CALL");
            if (age >= rider && primary) actions.add("ADD_TIP");
            if (age >= backup && primary) actions.add("SWITCH_PROVIDER");
        }
        if (age > alert) actions.add("ALERT");
        actions.removeAll(done);
        return actions;
    }
}
