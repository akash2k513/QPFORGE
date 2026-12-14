package com.qpforge.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Serves the React app for its client-side routes (the built files are packed into the jar). */
@Controller
public class SpaController {
    @GetMapping({"/", "/login", "/register", "/new", "/bank", "/account", "/papers/{id}"})
    public String index() { return "forward:/index.html"; }
}
