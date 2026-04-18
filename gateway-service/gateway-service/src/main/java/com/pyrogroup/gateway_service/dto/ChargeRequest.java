package com.pyrogroup.gateway_service.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ChargeRequest {
    private String msisdn;
    private double amount;

}