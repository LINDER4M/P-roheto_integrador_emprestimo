package com.emprestimodeequipamentos.api.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class TesteController {

    @GetMapping("/")
    public String inicio() {
        return "forward:/index.html";
    }
}
