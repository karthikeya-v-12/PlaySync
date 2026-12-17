package com.playsync.strategy;

import com.playsync.entity.AllocationMode;
import com.playsync.entity.Booking;

public interface BookingAllocationStrategy {

    AllocationMode supports();

    Booking allocate(AllocationCommand command);
}
