package rs.sep.psp.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "payment_methods")
public class PaymentMethod {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true, updatable = false, length = 16)
    private PaymentMethodCode code;

    @Column(nullable = false)
    private boolean available;

    protected PaymentMethod() {
    }

    public boolean isAvailable() {
        return available;
    }

    public UUID getId() {
        return id;
    }

    public PaymentMethodCode getCode() {
        return code;
    }
}
