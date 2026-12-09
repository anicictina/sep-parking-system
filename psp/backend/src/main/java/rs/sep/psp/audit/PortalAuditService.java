package rs.sep.psp.audit;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.sep.psp.identity.PortalUserRepository;
import rs.sep.psp.merchant.MerchantRepository;

@Service
public class PortalAuditService {

    private final AuditEventRepository events;
    private final PortalUserRepository users;
    private final MerchantRepository merchants;

    public PortalAuditService(AuditEventRepository events, PortalUserRepository users, MerchantRepository merchants) {
        this.events = events;
        this.users = users;
        this.merchants = merchants;
    }

    @Transactional
    public void record(AuditEventType type, AuditOutcome outcome, UUID actorId, UUID merchantId) {
        record(type, outcome, actorId, merchantId, null);
    }

    @Transactional
    public void record(AuditEventType type, AuditOutcome outcome, UUID actorId, UUID merchantId, UUID correlationId) {
        var actor = actorId == null ? null : users.getReferenceById(actorId);
        var merchant = merchantId == null ? null : merchants.getReferenceById(merchantId);
        events.save(new AuditEvent(actor, merchant, type, outcome, correlationId));
    }
}
