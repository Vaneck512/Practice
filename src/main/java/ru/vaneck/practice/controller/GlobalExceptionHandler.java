package ru.vaneck.practice.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.unit.DataSize;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@ControllerAdvice
public class GlobalExceptionHandler {

    @Value("${spring.servlet.multipart.max-file-size}")
    private DataSize maxFileSize;

    @ModelAttribute("maxFileSizeBytes")
    public long getMaxFileSizeBytes() {
        return maxFileSize.toBytes();
    }

    @ModelAttribute("maxFileSizeMb")
    public long getMaxFileSizeMb() {
        return maxFileSize.toMegabytes();
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleMaxSizeException(MaxUploadSizeExceededException exc, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("error",
            "Файл слишком большой! Максимально допустимый размер — " + maxFileSize.toMegabytes() + " МБ.");
        return "redirect:/";
    }
}
