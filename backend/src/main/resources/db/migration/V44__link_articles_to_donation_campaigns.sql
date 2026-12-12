CREATE TABLE donation_campaign_articles (
    article_id VARCHAR(36) NOT NULL PRIMARY KEY,
    donation_campaign_id BIGINT NOT NULL,
    CONSTRAINT fk_article_donation_campaign FOREIGN KEY (donation_campaign_id)
        REFERENCES donation_campaigns(id) ON DELETE RESTRICT
);
