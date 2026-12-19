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
        // TODO 2 (saga) and TODO 3C (fallback).
        // This naive version only chains the calls. It has no compensation: improve it.
        // Use compensate(...) below and throw OnboardingFailed.
        employees.create(e, key);
        payroll.open(id, e.salaireMensuel());
        return new OnboardingResult(id, "COMPLETED", equipment.assign(id));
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
