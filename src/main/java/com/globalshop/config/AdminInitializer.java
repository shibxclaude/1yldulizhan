package com.globalshop.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.globalshop.user.UserService;

/** Creates the first admin account from ADMIN_EMAIL / ADMIN_PASSWORD when none exists. */
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final ShopProperties props;
    private final UserService userService;

    public AdminInitializer(ShopProperties props, UserService userService) {
        this.props = props;
        this.userService = userService;
    }

    @Override
    public void run(ApplicationArguments args) {
        var admin = props.admin();
        if (admin == null || !StringUtils.hasText(admin.email()) || !StringUtils.hasText(admin.password())) {
            log.info("ADMIN_PASSWORD not set; skipping admin bootstrap");
            return;
        }
        if (admin.password().length() < 10) {
            log.warn("ADMIN_PASSWORD is shorter than 10 characters; refusing to create admin");
            return;
        }
        userService.createAdminIfMissing(admin.email(), admin.password());
        if ("mock".equalsIgnoreCase(props.payment().provider())) {
            log.warn("Payment provider is MOCK: orders can be marked paid without real payment. Do not use in production.");
        }
    }
}
