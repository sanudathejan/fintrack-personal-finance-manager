package com.fintrack.api;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

import com.fintrack.service.ReportService;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
class ReportController {
	private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);
	private final ReportService reports;

	ReportController(ReportService reports) {
		this.reports = reports;
	}

	@GetMapping(value = "/csv", produces = "text/csv")
	ResponseEntity<byte[]> csv(@AuthenticationPrincipal UUID owner, @RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to) {
		return download(reports.csv(owner, from, to), CSV);
	}

	@GetMapping(value = "/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
	ResponseEntity<byte[]> pdf(@AuthenticationPrincipal UUID owner, @RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to) {
		return download(reports.pdf(owner, from, to), MediaType.APPLICATION_PDF);
	}

	private ResponseEntity<byte[]> download(ReportService.Download file, MediaType type) {
		return ResponseEntity.ok().contentType(type).cacheControl(CacheControl.noStore())
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment().filename(file.filename()).build().toString())
				.body(file.bytes());
	}
}
