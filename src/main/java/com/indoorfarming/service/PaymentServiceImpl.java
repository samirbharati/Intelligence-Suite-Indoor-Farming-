package com.indoorfarming.service;

import com.indoorfarming.dto.*;
import com.indoorfarming.entity.PaymentTransaction;
import com.indoorfarming.entity.SubscriptionPlan;
import com.indoorfarming.entity.User;
import com.indoorfarming.repository.PaymentTransactionRepository;
import com.indoorfarming.repository.SubscriptionPlanRepository;
import com.indoorfarming.service.MailService;
import com.indoorfarming.service.PaymentService;
import com.indoorfarming.service.SubscriptionService;
import com.indoorfarming.security.JwtService;
import com.razorpay.*;
import lombok.RequiredArgsConstructor;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    @Value("${razorpay.key.id}")
    private String keyId;

    @Value("${razorpay.key.secret}")
    private String keySecret;

    private final PaymentTransactionRepository repository;
    private final MailService mailService;
    private final OrderService orderService;
    private final com.indoorfarming.repository.OrderRepository orderRepository;
    private final SubscriptionService subscriptionService;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final JwtService jwtService;

 
    @Override
    public PaymentResponseDto createOrder(PaymentRequestDto dto, User user) {

        try {
            System.out.println("=== RAZORPAY ORDER CREATION START ===");
            System.out.println("User: " + user.getEmail());
            System.out.println("Order ID: " + dto.getOrderId());
            System.out.println("Amount: ₹" + dto.getAmount());
            System.out.println("Razorpay Key ID: " + keyId);
            System.out.println("Razorpay Key Secret: " + (keySecret != null ? "***" + keySecret.substring(Math.max(0, keySecret.length() - 4)) : "NULL"));
            
            RazorpayClient client =
                    new RazorpayClient(keyId, keySecret);

            JSONObject orderRequest = new JSONObject();
            long amountInPaise = Math.round(dto.getAmount() * 100);
            orderRequest.put("amount", amountInPaise);
            orderRequest.put("currency", "INR");
            orderRequest.put("receipt", "rcpt_" + System.currentTimeMillis());
            orderRequest.put("payment_capture", 1); // 1 means auto-capture

            System.out.println("Razorpay Order Request: " + orderRequest.toString());
            System.out.println("Amount in Paise: " + amountInPaise);

            com.razorpay.Order razorpayOrder = client.orders.create(orderRequest);
            System.out.println("✅ Generated Razorpay Order ID: " + razorpayOrder.get("id"));

            // If it's a marketplace order, link it to our internal order
            if (!"SUBSCRIPTION".equalsIgnoreCase(dto.getOrderType())) {
                com.indoorfarming.entity.Order internalOrder = orderRepository.findById(dto.getOrderId())
                        .orElseThrow(() -> new RuntimeException("Order not found"));

                internalOrder.setRazorpayOrderId(razorpayOrder.get("id"));
                orderRepository.save(internalOrder);

                PaymentTransaction transaction = new PaymentTransaction();
                transaction.setUser(user);
                transaction.setOrder(internalOrder);
                transaction.setAmount(dto.getAmount());
                transaction.setPaymentGateway("RAZORPAY");
                transaction.setTransactionId(razorpayOrder.get("id"));
                transaction.setPaymentStatus("PENDING");
                transaction.setPaymentDate(LocalDateTime.now());
                repository.save(transaction);
            }
            
            System.out.println("=== RAZORPAY ORDER CREATION SUCCESS ===");

            PaymentResponseDto response = PaymentResponseDto.builder()
                    .razorpayOrderId(razorpayOrder.get("id"))
                    .paymentStatus("ORDER_CREATED")
                    .amount(amountInPaise)
                    .currency("INR")
                    .keyId(this.keyId)
                    .build();

            return response;

        } catch (Exception e) {
            System.err.println("=== RAZORPAY ORDER CREATION FAILED ===");
            e.printStackTrace(); // Print full stack trace
            System.err.println("Razorpay Error Details: " + e.getMessage());
            System.err.println("Error Class: " + e.getClass().getName());
            throw new RuntimeException("Failed to create Razorpay order: " + e.getMessage(), e);
        }
    }

    @Override
    public void verifyPayment(String razorpayOrderId,
                              String razorpayPaymentId,
                              String razorpaySignature,
                              User user) {

        try {
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", razorpayOrderId);
            attributes.put("razorpay_payment_id", razorpayPaymentId);
            attributes.put("razorpay_signature", razorpaySignature);

            boolean isValid = Utils.verifyPaymentSignature(attributes, keySecret);

            if (!isValid) {
                throw new RuntimeException("Payment verification failed");
            }

            PaymentTransaction transaction =
                    repository.findByTransactionId(razorpayOrderId)
                            .orElseThrow(() ->
                                    new RuntimeException("Transaction not found"));

            transaction.setPaymentStatus("SUCCESS");
            transaction.setTransactionId(razorpayPaymentId); // Update with actual payment ID
            repository.save(transaction);

            // Confirm the order and reduce stock
            orderService.confirmOrder(transaction.getOrder().getId());

            // Update order with payment ID
            com.indoorfarming.entity.Order order = transaction.getOrder();
            order.setRazorpayPaymentId(razorpayPaymentId);
            orderRepository.save(order);
         
            mailService.sendInvoiceEmail(
                    user.getEmail(),
                    user.getName(),
                    razorpayPaymentId,
                    transaction.getAmount(),
                    "Order #" + order.getId()
            );

        } catch (Exception e) {
            throw new RuntimeException("Payment verification failed: " + e.getMessage());
        }
    }
    
    @Override
    public AuthResponseDto verifySubscriptionPayment(String razorpayOrderId,
                                           String razorpayPaymentId,
                                           String razorpaySignature,
                                           Long planId,
                                           User user) {
        
        try {
            // ✅ STEP 1: Verify payment signature using standard method
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", razorpayOrderId);
            attributes.put("razorpay_payment_id", razorpayPaymentId);
            attributes.put("razorpay_signature", razorpaySignature);

            boolean isValid = Utils.verifyPaymentSignature(attributes, keySecret);
            
            if (!isValid) {
                throw new RuntimeException("Payment verification failed");
            }
            
            // ✅ STEP 2: Activate subscription (this will also upgrade user role to SUBSCRIBED_USER)
            subscriptionService.subscribe(user, planId);
            
            // ✅ STEP 3: Send confirmation email
            SubscriptionPlan plan = subscriptionPlanRepository.findById(planId)
                    .orElseThrow(() -> new RuntimeException("Plan not found"));
            
            mailService.sendSubscriptionConfirmationEmail(
                    user.getEmail(),
                    user.getName(),
                    plan.getName(),
                    plan.getPrice()
            );

            // ✅ STEP 4: Return new token and updated user info
            String newToken = jwtService.generateToken(user);
            UserResponseDto userDto = UserResponseDto.builder()
                    .id(user.getId())
                    .name(user.getName())
                    .email(user.getEmail())
                    .role(user.getRole().name())
                    .mobileNumber(user.getMobileNumber())
                    .verified(user.isVerified())
                    .build();

            return AuthResponseDto.builder()
                    .token(newToken)
                    .user(userDto)
                    .build();
            
        } catch (Exception e) {
            throw new RuntimeException("Subscription payment verification failed: " + e.getMessage());
        }
    }

    @Override
    public Object getPaymentDetails(String razorpayPaymentId) {
        try {
            RazorpayClient client = new RazorpayClient(keyId, keySecret);
            Payment payment = client.payments.fetch(razorpayPaymentId);
            return payment.toString(); // Return as JSON string for easy diagnostic
        } catch (RazorpayException e) {
            throw new RuntimeException("Failed to fetch payment details: " + e.getMessage());
        }
    }
}
