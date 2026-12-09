import { AbstractControl, ValidatorFn } from '@angular/forms';

export const newPasswordValidator: ValidatorFn = (control: AbstractControl<string>) => {
  const value = control.value;
  return value.trim() && [...value].length >= 15 && new TextEncoder().encode(value).length <= 72
    ? null : { passwordPolicy: true };
};

export const httpsUrlValidator: ValidatorFn = (control: AbstractControl<string>) => {
  try {
    const url = new URL(control.value);
    return /^https:\/\//i.test(control.value) && url.hostname && !url.username && !url.password
      && url.port !== '0' && !/[#\\\s]/.test(control.value)
      ? null : { httpsUrl: true };
  } catch {
    return { httpsUrl: true };
  }
};
