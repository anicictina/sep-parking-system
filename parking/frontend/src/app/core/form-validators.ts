import { AbstractControl, ValidatorFn } from '@angular/forms';

export const newPasswordValidator: ValidatorFn = (control: AbstractControl<string>) => {
  const value = control.value;
  return value.trim() && [...value].length >= 12 && new TextEncoder().encode(value).length <= 72
    ? null : { passwordPolicy: true };
};
