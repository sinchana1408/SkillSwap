export function passwordChecks(password) {
  return [
    ['12–72 UTF-8 bytes', password.length >= 12 && new TextEncoder().encode(password).length <= 72],
    ['A letter', /\p{L}/u.test(password)], ['A digit', /\p{Nd}/u.test(password)],
    ['A symbol', /[^\p{L}\p{Nd}\s]/u.test(password)],
  ];
}
