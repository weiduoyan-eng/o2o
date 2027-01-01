package com.o2o.trade.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.DeliveryPoint;
import com.o2o.common.ErrorCode;
import com.o2o.common.SettlementMath;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CriticalWorkflowTest {
    @Test
    void doesNotReleaseStockWhenAnotherWorkerWonTheOrder() {
        var jdbc=mock(JdbcTemplate.class);
        var recorder=mock(StatusLogRecorder.class);
        var worker=new OrderCancelTxService(jdbc,recorder);
        assertFalse(worker.expire("O-paid"));
        verify(jdbc).update(contains("status='PENDING_PAY'"),eq("O-paid"));
        verifyNoMoreInteractions(jdbc);
        verifyNoInteractions(recorder);
    }

    @Test
    void expiredOrderClosesOpenPaymentAfterItsReservationIsReleased() {
        var jdbc=mock(JdbcTemplate.class);
        var recorder=mock(StatusLogRecorder.class);
        when(jdbc.update(contains("pay_expire_at<=CURRENT_TIMESTAMP"),eq("O-expired"))).thenReturn(1);
        when(jdbc.queryForObject(anyString(),eq(Long.class),eq("O-expired"))).thenReturn(1001L);
        var worker=new OrderCancelTxService(jdbc,recorder);
        assertTrue(worker.expire("O-expired"));
        var sequence=inOrder(jdbc,recorder);
        sequence.verify(jdbc).update(contains("pay_expire_at<=CURRENT_TIMESTAMP"),eq("O-expired"));
        sequence.verify(jdbc).update(contains("SET status = 'RELEASED'"),eq("O-expired"));
        sequence.verify(jdbc).update(contains("SET status = 'CLOSED'"),any(),eq("O-expired"));
        sequence.verify(recorder).record(eq("O-expired"),eq("PENDING_PAY"),eq("CANCELLED"),eq("SYSTEM"),anyString());
    }

    @Test
    void stateMachinePreventsSkippedAndTerminalTransitions() {
        List<String> states=List.of("CREATED","WAIT_ACCEPT","ACCEPTED","PICKED","DELIVERING","SIGNED","CANCELLED");
        for (int from=0;from<states.size();from++) {
            for (int to=0;to<states.size();to++) {
                boolean expected=from<5 && (to==from+1 || to==6);
                assertEquals(expected,DeliveryCallbackApplyService.canTransition(states.get(from),states.get(to)),
                        states.get(from)+" -> "+states.get(to));
            }
        }
    }

    @Test
    void chargesByExactThreshold() {
        assertEquals(new BigDecimal("5.00"),DeliveryPoint.fee(new BigDecimal("28.99"),3));
        assertEquals(new BigDecimal("8.00"),DeliveryPoint.fee(new BigDecimal("28.99"),3.001));
        assertEquals(new BigDecimal("0.00"),DeliveryPoint.fee(new BigDecimal("29.00"),80));
    }

    @Test
    void partialAndFullReversalConserveCents() {
        var ratios=SettlementMath.STANDARD;
        var paid=new BigDecimal("29.90");
        var gross=SettlementMath.allocate(paid,ratios);
        assertEquals(Map.of("WAREHOUSE",new BigDecimal("5.98"),"MARKET",new BigDecimal("1.50"),
                "HQ",new BigDecimal("22.42")),gross);
        assertEquals(gross,SettlementMath.reverse(paid,ratios,gross));
        var partial=SettlementMath.reverse(new BigDecimal("10.01"),ratios,gross);
        assertEquals(Map.of("WAREHOUSE",new BigDecimal("2.00"),"MARKET",new BigDecimal("0.50"),
                "HQ",new BigDecimal("7.51")),partial);
        for (String party : gross.keySet()) assertTrue(partial.get(party).compareTo(gross.get(party))<=0);
    }

    @Test
    void rejectsInvalidSnapshotRatios() {
        var failure=assertThrows(BizException.class,() -> SettlementMath.snapshot(new ObjectMapper(),
                "{\"warehouse\":0.2,\"market\":0.1,\"hq\":0.8}"));
        assertEquals(ErrorCode.INVALID_STATE_TRANSITION,failure.getErrorCode());
    }
}
