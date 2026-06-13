package com.fst.settat.gestion_salles_edt.dto;
import lombok.Data;

@Data
public class LoginRequest {
    private String username;
    private String password;
}