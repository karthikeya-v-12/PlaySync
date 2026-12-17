package com.playsync.scheduler;

import com.playsync.service.WaitlistService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class WaitlistCascadeScheduler {

    private final WaitlistService waitlistService;
    private final TransactionTemplate transactionTemplate;

    public WaitlistCascadeScheduler(
            WaitlistService waitlistService,
            TransactionTemplate transactionTemplate) {
        this.waitlistService = waitlistService;
        this.transactionTemplate = transactionTemplate;
    }

    @Scheduled(fixedDelayString = "${playsync.scheduler.waitlist-interval-ms:10000}")
    public void sweepExpiredWaitlistOffers() {
        while (true) {
            Boolean processed = transactionTemplate.execute(status -> waitlistService.processNextExpiredOffer());
            if (!Boolean.TRUE.equals(processed)) {
                break;
            }
        }
    }
}
