package com.lau.igaccounts.ocr;

import com.lau.igaccounts.domain.Account;

/** Usuario detectado, con la confianza del OCR y la imagen de origen. */
public record OcrCandidate(Account account, float confidence, String source) {
}
