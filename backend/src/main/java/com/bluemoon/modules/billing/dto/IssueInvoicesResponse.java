package com.bluemoon.modules.billing.dto;

public record IssueInvoicesResponse(
        Long feePeriodId,
        int createdCount,
        int skippedCount,
        int emailsQueued
) {}
