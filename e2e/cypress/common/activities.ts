import { E2ActivityChecker } from '../compounds/E2ActivityChecker';

export function openLatestActivity(type: string) {
  new E2ActivityChecker().openLatestActivity(type);
  return cy;
}

export function assertActivityDetails(expectedTexts: string[]) {
  new E2ActivityChecker().assertActivityDetails(expectedTexts);
  return cy;
}
