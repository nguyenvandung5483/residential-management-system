package com.bluemoon.modules.donation.service;

import java.time.LocalDate;

public record DonationCampaignEmail(String recipientEmail, String recipientName, String code,
        String name, String purpose, LocalDate startsOn, LocalDate endsOn) {}
