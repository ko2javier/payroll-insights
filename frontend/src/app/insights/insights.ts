import { CurrencyPipe, DecimalPipe, NgTemplateOutlet } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';

import { CatalogService } from '../catalog/catalog.service';
import { CompanySummary, LocalStats, UsdStats } from './insights.model';
import { InsightsService } from './insights.service';

const USD = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', maximumFractionDigits: 0 });
const USD_THOUSANDS = new Intl.NumberFormat('en-US', {
  style: 'currency',
  currency: 'USD',
  notation: 'compact',
  maximumFractionDigits: 0,
});

// Positions in % of the bar width, and the figures in words
interface RangeBar {
  whiskerLeft: number;
  whiskerWidth: number;
  boxLeft: number;
  boxWidth: number;
  median: number;
  label: string;
}

@Component({
  selector: 'app-insights',
  imports: [CurrencyPipe, DecimalPipe, NgTemplateOutlet],
  templateUrl: './insights.html',
  styleUrl: './insights.scss',
})
export class Insights implements OnInit {
  private readonly service = inject(InsightsService);

  protected readonly catalog = toSignal(inject(CatalogService).catalog());
  protected readonly summary = signal<CompanySummary | undefined>(undefined);

  protected readonly byCountry = signal<LocalStats[]>([]);
  protected readonly byJobTitle = signal<LocalStats[]>([]);
  protected readonly byDepartment = signal<UsdStats[]>([]);
  // Every country with every job title: the KPI and the job title totals don't change while comparing
  private readonly allCountries = signal<LocalStats[]>([]);

  protected readonly comparing = signal(false);
  protected readonly selectedCountry = signal('US');

  ngOnInit() {
    this.service.summary().subscribe((summary) => this.summary.set(summary));
    this.loadCountries(undefined);
    this.loadJobTitlesIn(this.selectedCountry());
    this.service.byDepartment().subscribe((stats) => this.byDepartment.set(stats));
  }

  // "All job titles" has an empty value, which means no filter.
  protected onCompareJobTitle(event: Event) {
    const jobTitle = (event.target as HTMLSelectElement).value;
    this.loadCountries(jobTitle || undefined);
  }

  protected onCountry(event: Event) {
    const countryCode = (event.target as HTMLSelectElement).value;
    this.selectedCountry.set(countryCode);
    this.loadJobTitlesIn(countryCode);
  }

  // 602,615,930 → "$602.6M", 5,326,031,100 INR → "₹5.33B": one decimal, or three significant digits
  // when that says more (5.33 rather than 5.3).
  protected compact(amount: number | undefined, currency: string): string {
    if (amount === undefined) {
      return '';
    }
    // roundingPriority works in every current browser, but TypeScript only types it from ES2023
    // and this project targets ES2022: hence the assertion instead of an inline object.
    const options = {
      style: 'currency',
      currency,
      notation: 'compact',
      maximumFractionDigits: 1,
      maximumSignificantDigits: 3,
      roundingPriority: 'morePrecision',
    } as Intl.NumberFormatOptions;
    return new Intl.NumberFormat('en-US', options).format(amount);
  }

  protected countryName(code: string | undefined): string {
    return this.catalog()?.countries.find((country) => country.code === code)?.name ?? code ?? '';
  }

  // The country with the most employees.
  protected largestMarket(): LocalStats | undefined {
    let largest: LocalStats | undefined;
    for (const country of this.allCountries()) {
      if (!largest || country.headcount > largest.headcount) {
        largest = country;
      }
    }
    return largest;
  }

  // The selected country's own row from the per-country figures, so its total comes from SQL too.
  protected countryTotal(): LocalStats | undefined {
    return this.allCountries().find((country) => country.name === this.selectedCountry());
  }

  protected departmentOf(jobTitle: string): string {
    return this.catalog()?.jobTitles.find((title) => title.name === jobTitle)?.department ?? '';
  }

  // Range figures in whole thousands, $74K: a range is read at a glance, and the hover has the exact ones
  protected thousands(amount: number): string {
    return USD_THOUSANDS.format(amount);
  }

  // Where each mark of a range bar goes, as a % of the bar. The scale runs from the lowest salary in the
  // table to the highest, in USD so that rows in different currencies can be compared.
  protected range(row: UsdStats, rows: UsdStats[]): RangeBar {
    const low = Math.min(...rows.map((r) => r.minSalaryUsd));
    const high = Math.max(...rows.map((r) => r.maxSalaryUsd));
    // Multiplying before dividing keeps round figures round: 30,000 of 100,000 is 30, not 30.000000000000004
    const at = (usd: number) => (high > low ? Math.round(((usd - low) * 10000) / (high - low)) / 100 : 50);
    const usd = (amount: number) => USD.format(amount);
    return {
      whiskerLeft: at(row.minSalaryUsd),
      whiskerWidth: at(row.maxSalaryUsd) - at(row.minSalaryUsd),
      boxLeft: at(row.p25SalaryUsd),
      boxWidth: at(row.p75SalaryUsd) - at(row.p25SalaryUsd),
      median: at(row.medianSalaryUsd),
      label:
        `Min ${usd(row.minSalaryUsd)} · 25th percentile ${usd(row.p25SalaryUsd)} · ` +
        `median ${usd(row.medianSalaryUsd)} · 75th percentile ${usd(row.p75SalaryUsd)} · max ${usd(row.maxSalaryUsd)}`,
    };
  }

  // Percentage of the company payroll, for the bar next to each department.
  protected shareOfPayroll(department: UsdStats): number {
    const total = this.summary()?.totalPayrollUsd;
    return total ? (department.totalPayrollUsd / total) * 100 : 0;
  }

  private loadCountries(jobTitle: string | undefined) {
    this.comparing.set(jobTitle !== undefined);
    this.service.byCountry(jobTitle).subscribe((stats) => {
      // Largest country first: 7 rows, sorted here rather than in the SQL shared with other screens
      this.byCountry.set([...stats].sort((a, b) => b.headcount - a.headcount));
      if (jobTitle === undefined) {
        this.allCountries.set(stats);
      }
    });
  }

  private loadJobTitlesIn(countryCode: string) {
    this.service.byJobTitleIn(countryCode).subscribe((stats) => this.byJobTitle.set(stats));
  }
}
