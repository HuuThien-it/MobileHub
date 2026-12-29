package vn.edu.qnu.mobilehub.sales;

import org.springframework.stereotype.Component;
/** Thanh toán mô phỏng, không gọi cổng thanh toán. */
@Component
public class PaymentSimulation {
    public boolean accept(boolean simulateFailure) { return !simulateFailure; }
}
