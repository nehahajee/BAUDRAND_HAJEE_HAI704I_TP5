package hai704i.onboarding;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** The orchestrator: it knows the steps, their order and their compensations. */
@Service
public class OnboardingService {

    private static final Logger log = LoggerFactory.getLogger(OnboardingService.class);

    private final EmployeeClient employees;
    private final PayrollClient payroll;
    private final EquipmentClient equipment;

    OnboardingService(EmployeeClient employees, PayrollClient payroll, EquipmentClient equipment) {
        this.employees = employees;
        this.payroll = payroll;
        this.equipment = equipment;
    }

    public OnboardingResult onboard(NewEmployee e) {
        String id = e.matricule();
        // One new key per onboarding request
        String key = UUID.randomUUID().toString();
        employees.create(e, key);

        try {
            Retry.run(() -> payroll.open(id, e.salaireMensuel()));
        } catch (ServiceRefused | ServiceUnreachable ex) {
            cancel(id);
            throw new OnboardingFailed(ex.getMessage(), isOutage(ex));
        }

        try {
            String laptopId = equipment.assign(id);
            return new OnboardingResult(id, "COMPLETED", laptopId);
        } catch (ServiceRefused | ServiceUnreachable ex) {
            if (isOutage(ex)) {
                // Equipment is down or slow: keep the employee and the account, assign the laptop later
                log.warn("equipment unavailable, onboarding of {} pending: {}", id, ex.getMessage());
                return new OnboardingResult(id, "EQUIPMENT_PENDING", null);
            }
            cancel(id);
            throw new OnboardingFailed(ex.getMessage(), false);
        }
    }

    private void cancel(String id) {
        compensate("payroll", () -> payroll.close(id));
        compensate("employee", () -> employees.delete(id));
    }

    private static boolean isOutage(RuntimeException ex) {
        return ex instanceof ServiceUnreachable
                || ex instanceof ServiceRefused refused && refused.status() >= 500;
    }

    /** A failing compensation must not stop the next ones. */
    private void compensate(String name, Runnable action) {
        try {
            action.run();
            log.info("compensation done: {}", name);
        } catch (RuntimeException e) {
            log.error("compensation FAILED: {}", name, e);
        }
    }
}
