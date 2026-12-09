package rs.sep.bank.payment;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

/** Spec. 4d: one form is bound to exactly one transaction — reached only via its unguessable {@code paymentId}. */
@Controller
class PaymentFormController {

    private final PaymentFormService forms;

    PaymentFormController(PaymentFormService forms) {
        this.forms = forms;
    }

    @GetMapping("/pay/{paymentId}")
    String view(@PathVariable String paymentId, Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        var formView = forms.view(paymentId);
        if (formView.closed()) {
            model.addAttribute("reason", formView.closedReason());
            return "pay-closed";
        }
        model.addAttribute("amount", formView.amount());
        model.addAttribute("currency", formView.currency());
        model.addAttribute("form", new CardPaymentForm());
        return "pay-form";
    }

    @PostMapping("/pay/{paymentId}")
    String submit(@PathVariable String paymentId, @ModelAttribute("form") CardPaymentForm form, Model model,
                  HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        var result = forms.submit(paymentId, form);
        return switch (result.outcome()) {
            case REDIRECT -> "redirect:" + result.redirectUrl();
            case CLOSED -> {
                model.addAttribute("reason", "Sesija plaćanja nije više aktivna.");
                yield "pay-closed";
            }
            case FORM_ERROR -> {
                var formView = forms.view(paymentId);
                model.addAttribute("amount", formView.amount());
                model.addAttribute("currency", formView.currency());
                model.addAttribute("error", result.errorMessage());
                model.addAttribute("form", new CardPaymentForm());
                yield "pay-form";
            }
        };
    }
}
