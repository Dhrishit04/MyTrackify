package com.mytrackify.notification;

/** Wire contract with the backend (its copy lives in EmailPublisher). JSON: {"to","subject","body"}. */
public record EmailMessage(String to, String subject, String body) {}
