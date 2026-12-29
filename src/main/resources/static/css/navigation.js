"use strict";

document.querySelectorAll(".sidebar nav a").forEach((link) => {
    const current = window.location.pathname.replace(/\/+$/, "");
    const target = new URL(link.href).pathname.replace(/\/+$/, "");

    const active =
        current === target ||
        current.startsWith(target + "/");

    link.classList.toggle("active", active);

    if (active) {
        link.setAttribute("aria-current", "page");
    } else {
        link.removeAttribute("aria-current");
    }
});
