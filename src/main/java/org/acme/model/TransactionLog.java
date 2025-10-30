package org.acme.model;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "transaction_log")
public class TransactionLog extends PanacheEntity {

    @Column(unique = true)
    public String eventId;

    @Column(name = "event_type")
    public String eventType;

    @Column(name = "policy_id")
    public String policyId;

    @Column(name = "user_id_hash")
    public String userIdHash;

    @Column(name = "amount")
    public Double amount;

    @Column(name = "net_amount")
    public Double netAmount;

    @Column(name = "risk_score")
    public String riskScore;

    @Column(name = "processed_at")
    public LocalDateTime processedAt;

    @Column(name = "created_at")
    public LocalDateTime createdAt;

    // Pre-persist hook
    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}