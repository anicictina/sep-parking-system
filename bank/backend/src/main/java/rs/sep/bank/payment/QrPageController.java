package rs.sep.bank.payment;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;
import rs.sep.bank.payment.QrPaymentService.QrStatusView;

/** Spec. "2. Plaćanje QR kodom": the PAYMENT_URL page that shows the IPS QR code instead of the card form. */
@Controller
class QrPageController {

    private final QrPaymentService qrPayments;

    QrPageController(QrPaymentService qrPayments) {
        this.qrPayments = qrPayments;
    }

    @GetMapping("/qr/{paymentId}")
    String view(@PathVariable String paymentId, Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        var page = qrPayments.page(paymentId);
        if (page.closed()) {
            model.addAttribute("reason", page.closedReason());
            return "pay-closed";
        }
        model.addAttribute("page", page);
        model.addAttribute("paymentId", paymentId);
        return "pay-qr";
    }

    @GetMapping(value = "/qr/{paymentId}/image.png", produces = MediaType.IMAGE_PNG_VALUE)
    ResponseEntity<byte[]> image(@PathVariable String paymentId) {
        byte[] png = qrPayments.image(paymentId);
        if (png == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_PNG).body(png);
    }

    @GetMapping("/qr/{paymentId}/status")
    @ResponseBody
    ResponseEntity<QrStatusView> status(@PathVariable String paymentId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(qrPayments.status(paymentId));
    }
}
