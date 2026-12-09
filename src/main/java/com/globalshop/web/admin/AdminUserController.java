package com.globalshop.web.admin;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.globalshop.common.BusinessException;
import com.globalshop.user.Role;
import com.globalshop.user.ShopUserPrincipal;
import com.globalshop.user.UserService;

@Controller
@RequestMapping("/admin/users")
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("page", userService.search(q,
                PageRequest.of(Math.max(page, 0), 20, Sort.by("createdAt").descending())));
        model.addAttribute("q", q);
        model.addAttribute("roles", Role.values());
        model.addAttribute("nav", "users");
        return "admin/users";
    }

    @PostMapping("/{id}/enabled")
    public String setEnabled(@PathVariable Long id, @RequestParam boolean enabled,
                             @AuthenticationPrincipal ShopUserPrincipal me, RedirectAttributes ra) {
        try {
            userService.setEnabled(id, enabled, me.getId());
            ra.addFlashAttribute("message", enabled ? "已启用" : "已禁用，对方当前的登录已失效");
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/{id}/role")
    public String setRole(@PathVariable Long id, @RequestParam Role role,
                          @AuthenticationPrincipal ShopUserPrincipal me, RedirectAttributes ra) {
        try {
            userService.setRole(id, role, me.getId());
            ra.addFlashAttribute("message", "角色已更新，对方当前的登录已失效，需重新登录");
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }
}
