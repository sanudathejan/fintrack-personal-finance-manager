package com.fintrack.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.fintrack.api.ApiFailure;
import com.fintrack.entity.Transaction;
import com.fintrack.enums.TransactionType;
import com.fintrack.repository.TransactionRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.fintrack.service.LedgerService.money;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ReportService {
	private static final int CSV_LIMIT = 5_000;
	private static final int PDF_LIMIT = 750;
	private final TransactionRepository transactions;
	private final InsightsService insights;
	private final Clock clock;

	public ReportService(TransactionRepository transactions, InsightsService insights, Clock clock) {
		this.transactions = transactions;
		this.insights = insights;
		this.clock = clock;
	}

	public Download csv(UUID owner, LocalDate from, LocalDate to) {
		var period = insights.range(from, to, 1, 12);
		var rows = rows(owner, period, CSV_LIMIT);
		String currency = insights.currency(owner);
		var csv = new StringBuilder("id,transactionDate,type,amount,currency,account,category,description\r\n");
		for (var row : rows) {
			String data = Stream.of(row.getId().toString(), row.getTransactionDate().toString(), row.getType().name(),
					money(row.getAmount()), currency, spreadsheetText(row.getAccount().getName()),
					spreadsheetText(row.getCategory().getName()), spreadsheetText(row.getDescription()))
					.map(ReportService::csvCell).collect(Collectors.joining(","));
			csv.append(data).append("\r\n");
		}
		return new Download(filename(period, "csv"), csv.toString().getBytes(StandardCharsets.UTF_8));
	}

	public Download pdf(UUID owner, LocalDate from, LocalDate to) {
		var period = insights.range(from, to, 1, 12);
		var rows = rows(owner, period, PDF_LIMIT);
		var totals = insights.totals(owner, period.from(), period.to());
		var categories = insights.categories(owner, TransactionType.EXPENSE, period.from(), period.to());
		var lines = new ArrayList<String>();
		lines.add("Reporting period  " + period.from() + " to " + period.to().minusDays(1));
		lines.add("Currency  " + categories.currency());
		lines.add("Created  " + clock.instant());
		lines.add("");
		lines.add("Income  " + totals.income());
		lines.add("Expenses  " + totals.expenses());
		lines.add("Net cash flow  " + totals.netCashFlow());
		lines.add("");
		lines.add("CATEGORY SPENDING");
		if (categories.categories().isEmpty()) {
			lines.add("No expenses for this period.");
		}
		categories.categories().forEach(row -> lines.add(row.categoryName() + "  |  " + row.amount()));
		lines.add("");
		lines.add("TRANSACTIONS  (" + rows.size() + ")");
		rows.forEach(row -> lines.add(row.getTransactionDate() + "  |  " + row.getType() + "  |  "
				+ money(row.getAmount())));
		return new Download(filename(period, "pdf"), writePdf(lines));
	}

	private List<Transaction> rows(UUID owner, InsightsService.Period period, int limit) {
		var rows = transactions.reportRows(owner, period.from(), period.to(), PageRequest.of(0, limit + 1));
		if (rows.size() > limit) {
			throw new ApiFailure(HttpStatus.UNPROCESSABLE_CONTENT, "Report exceeds the row limit. Select a shorter period.");
		}
		return rows;
	}

	private String filename(InsightsService.Period period, String extension) {
		return "fintrack-" + period.from() + "-to-" + period.to().minusDays(1) + "." + extension;
	}

	/** Prefix user-controlled text that spreadsheet applications may treat as a formula. */
	static String spreadsheetText(String value) {
		if (value == null || value.isEmpty()) {
			return "";
		}
		int first = value.codePointAt(0);
		int significant = value.codePoints()
				.filter(point -> !Character.isWhitespace(point) && !Character.isSpaceChar(point) && point != 0xfeff)
				.findFirst().orElse(-1);
		return Character.isISOControl(first) || "=+-@＝＋－＠".indexOf(significant) >= 0 ? "'" + value : value;
	}

	private static String csvCell(String value) {
		return "\"" + value.replace("\"", "\"\"") + "\"";
	}

	private byte[] writePdf(List<String> lines) {
		try (var document = new PDDocument(); var bytes = new ByteArrayOutputStream()) {
			var heading = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
			var body = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
			document.getDocumentInformation().setTitle("FinTrack Financial Summary");
			for (int start = 0; start < lines.size(); start += 42) {
				var page = new PDPage(PDRectangle.A4);
				document.addPage(page);
				try (var content = new PDPageContentStream(document, page)) {
					content.setNonStrokingColor(new Color(18, 55, 66));
					content.beginText();
					content.setFont(heading, 22);
					content.newLineAtOffset(44, 788);
					content.showText("FinTrack Financial Summary");
					content.setFont(body, 10);
					content.newLineAtOffset(0, -30);
					for (int index = start; index < Math.min(start + 42, lines.size()); index++) {
						content.showText(fit(body, lines.get(index)));
						content.newLineAtOffset(0, -16);
					}
					content.endText();
				}
			}
			document.save(bytes);
			return bytes.toByteArray();
		} catch (IOException error) {
			throw new UncheckedIOException(error);
		}
	}

	private String fit(PDFont font, String line) throws IOException {
		var text = new StringBuilder();
		float width = 0;
		var letters = line.codePoints().iterator();
		while (letters.hasNext()) {
			int point = letters.nextInt();
			String glyph = Character.isISOControl(point) ? " " : Character.toString(point);
			float advance;
			try {
				advance = font.getStringWidth(glyph);
			} catch (IllegalArgumentException unsupportedGlyph) {
				glyph = "?";
				advance = font.getStringWidth(glyph);
			}
			if (width + advance > 49_000) {
				text.append("...");
				break;
			}
			text.append(glyph);
			width += advance;
		}
		return text.toString();
	}

	public record Download(String filename, byte[] bytes) {
	}
}
