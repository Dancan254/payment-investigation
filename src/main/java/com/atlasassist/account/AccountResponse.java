package com.atlasassist.account;

public record AccountResponse(String accountNumber, String customerName) {

    static AccountResponse from(Account account) {
        return new AccountResponse(account.getAccountNumber(), account.getCustomerName());
    }
}
