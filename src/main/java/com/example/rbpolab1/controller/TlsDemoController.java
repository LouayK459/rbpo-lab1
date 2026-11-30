package com.example.rbpolab1.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TlsDemoController {
    @GetMapping(value = "/lab6/https", produces = MediaType.TEXT_PLAIN_VALUE)
    public String show() {
        return "Lab 6: HTTPS OK";
    }
}
