package com.o2o.common;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.Map;

public final class WriteResult<T> {
    @JsonUnwrapped
    public final T entity;
    private final Map<String,Boolean> flags;

    public WriteResult(T entity, String action) {
        this.entity = entity;
        this.flags = Map.of(action, true);
    }

    public WriteResult(T entity, Map<String,Boolean> flags) {
        this.entity = entity;
        this.flags = Map.copyOf(flags);
    }

    @JsonAnyGetter
    public Map<String,Boolean> flags() { return flags; }
}
