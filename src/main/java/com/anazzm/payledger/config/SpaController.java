package com.anazzm.payledger.config;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Client-side routes must return the React page when they are opened directly or refreshed. */
@Hidden
@Controller
class SpaController {

    @GetMapping({"/login", "/register", "/wallet", "/send", "/admin", "/admin/*"})
    String index() {
        return "forward:/index.html";
    }
}
