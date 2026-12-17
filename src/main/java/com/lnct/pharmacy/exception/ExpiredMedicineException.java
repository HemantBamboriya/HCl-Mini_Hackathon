package com.lnct.pharmacy.exception;

/** Thrown when someone tries to sell a medicine whose batch has expired. */
public class ExpiredMedicineException extends BusinessException {
    public ExpiredMedicineException(String message) { super(message); }
}
