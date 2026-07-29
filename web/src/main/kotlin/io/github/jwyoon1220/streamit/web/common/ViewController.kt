package io.github.jwyoon1220.streamit.web.common

import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping

@Controller
class ViewController {

    @GetMapping("/")
    fun index(model: Model): String {
        model.addAttribute("activeNav", "home")
        return "index"
    }

    @GetMapping("/login")
    fun login(model: Model): String {
        model.addAttribute("activeNav", "login")
        return "login"
    }

    @GetMapping("/signup")
    fun signup(model: Model): String {
        model.addAttribute("activeNav", "signup")
        return "signup"
    }

    @GetMapping("/admin-login")
    fun adminLogin(model: Model): String {
        return "admin-login"
    }

    @GetMapping("/admin-dashboard")
    fun adminDashboard(model: Model): String {
        model.addAttribute("activeNav", "dashboard")
        return "admin-dashboard"
    }

    @GetMapping("/admin-invitations")
    fun adminInvitations(model: Model): String {
        model.addAttribute("activeNav", "invitations")
        return "admin-invitations"
    }

    @GetMapping("/my")
    fun myPage(model: Model): String {
        model.addAttribute("activeNav", "my")
        return "my"
    }

    @GetMapping("/songbook/manage")
    fun songbookManage(model: Model): String {
        model.addAttribute("activeNav", "songbook")
        return "songbook/manage"
    }

    @GetMapping("/songbook/{chzzkId}")
    fun songbookViewer(@org.springframework.web.bind.annotation.PathVariable chzzkId: String, model: Model): String {
        model.addAttribute("chzzkId", chzzkId)
        return "songbook/viewer"
    }

    @GetMapping("/security")
    fun security(): String = "security"

    @GetMapping("/terms")
    fun terms(): String = "terms"

    @GetMapping("/privacy")
    fun privacy(): String = "privacy"

    @GetMapping("/license")
    fun license(): String = "license"

    @GetMapping("/open-license")
    fun openLicense(): String = "open-license"
}
