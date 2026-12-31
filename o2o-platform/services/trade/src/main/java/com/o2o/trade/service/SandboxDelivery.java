package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.common.SandboxChannels;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class SandboxDelivery {
    private final SandboxChannels channels;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    public SandboxDelivery(SandboxChannels channels, org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.channels=channels;
        this.jdbc=jdbc;
    }
    boolean enabled() { return channels.enabled(); }

    record Dispatch(String no,String provider,int attempts) {}

    Dispatch dispatch(String order,String preferred) {
        String no = "D"+UUID.nameUUIDFromBytes(order.getBytes(StandardCharsets.UTF_8))
                .toString().replace("-","").substring(0,31);
        var details=jdbc.queryForMap("SELECT warehouse_id,address_json FROM t_order WHERE order_no=?",order);
        var providers = preferred==null ? List.of("PAOTUI-A","PAOTUI-B") : List.of(preferred);
        for (int index=0; index<providers.size(); index++) {
            String provider=providers.get(index);
            var result=channels.call("delivery","dispatch","dispatch:"+no+":"+provider,
                    Map.of("orderNo",order,"deliveryNo",no,"provider",provider,"details",details));
            if (!result.path("accepted").isBoolean())
                throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Missing dispatch acknowledgement");
            if (result.path("accepted").booleanValue()) return new Dispatch(no,provider,index+1);
        }
        throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"All delivery providers declined");
    }

    void switchProvider(String no,String oldProvider,String nextProvider) {
        var result=channels.call("delivery","switch","switch:"+no+":"+nextProvider,
                Map.of("deliveryNo",no,"fromProvider",oldProvider,"toProvider",nextProvider));
        if (!result.path("accepted").asBoolean())
            throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Provider switch not acknowledged");
    }
}
