package com.ajay.accountservice.model;
import java.math.BigDecimal;
public record Account(String accountId, String customerId, String accountType, BigDecimal balance) {}
