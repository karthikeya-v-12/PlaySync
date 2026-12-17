package com.playsync.strategy;

import com.playsync.entity.AllocationMode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class BookingAllocationStrategyResolver {

    private final Map<AllocationMode, BookingAllocationStrategy> strategies;

    public BookingAllocationStrategyResolver(List<BookingAllocationStrategy> strategyList) {
        this.strategies = new EnumMap<>(AllocationMode.class);
        for (BookingAllocationStrategy strategy : strategyList) {
            this.strategies.put(strategy.supports(), strategy);
        }
    }

    public BookingAllocationStrategy resolve(AllocationMode mode) {
        BookingAllocationStrategy strategy = strategies.get(mode);
        if (strategy == null) {
            throw new IllegalStateException("No allocation strategy registered for mode: " + mode);
        }
        return strategy;
    }
}
