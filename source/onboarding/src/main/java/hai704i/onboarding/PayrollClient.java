package hai704i.onboarding;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class PayrollClient {

    private record Account(String employeeId, BigDecimal monthlySalary) { }

    private final RestClient client;

    PayrollClient(ClientFactory factory, @Value("${payroll.base}") String base) {
        this.client = factory.create(base);
    }

    /** POST /api/v1/payroll-accounts */
    public void open(String employeeId, BigDecimal monthlySalary) {
        Remote.call("payroll", () -> client.post()
                .uri("/api/v1/payroll-accounts")
                .body(new Account(employeeId, monthlySalary))
                .retrieve()
                .toBodilessEntity());
    }

    /** DELETE /api/v1/payroll-accounts/{employeeId} */
    public void close(String employeeId) {
        Remote.call("payroll", () -> client.delete()
                .uri("/api/v1/payroll-accounts/{id}", employeeId)
                .retrieve()
                .toBodilessEntity());
    }
}
