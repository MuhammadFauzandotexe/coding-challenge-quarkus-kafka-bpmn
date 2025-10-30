package org.acme.repository;

import org.acme.model.TransactionLog;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class TransactionLogRepository implements PanacheRepository<TransactionLog> {

    public Optional<TransactionLog> findByEventId(String eventId) {
        return find("eventId", eventId).firstResultOptional();
    }

    public boolean existsByEventId(String eventId) {
        return find("eventId", eventId).count() > 0;
    }
}