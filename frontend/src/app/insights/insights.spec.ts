import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';

import { provideTestCatalog } from '../catalog/catalog.testing';
import { Insights } from './insights';
import { LocalStats, UsdStats } from './insights.model';
import { InsightsService } from './insights.service';

function local(name: string, currency: string, averageSalary: number, averageSalaryUsd: number): LocalStats {
  return {
    name,
    currency,
    headcount: 1,
    minSalary: averageSalary,
    maxSalary: averageSalary,
    averageSalary,
    p25Salary: averageSalary,
    medianSalary: averageSalary,
    p75Salary: averageSalary,
    totalPayroll: averageSalary,
    minSalaryUsd: averageSalaryUsd,
    maxSalaryUsd: averageSalaryUsd,
    averageSalaryUsd,
    p25SalaryUsd: averageSalaryUsd,
    medianSalaryUsd: averageSalaryUsd,
    p75SalaryUsd: averageSalaryUsd,
    totalPayrollUsd: averageSalaryUsd,
  };
}

const engineering: UsdStats = {
  name: 'Engineering',
  headcount: 3752,
  minSalaryUsd: 28474,
  maxSalaryUsd: 238900,
  averageSalaryUsd: 82137,
  p25SalaryUsd: 56210,
  medianSalaryUsd: 74480,
  p75SalaryUsd: 101350,
  totalPayrollUsd: 308178714,
};

const unitedStates: LocalStats = {
  ...local('US', 'USD', 104545, 104545),
  headcount: 2480,
  minSalaryUsd: 80000,
  maxSalaryUsd: 140000,
};

const summary = {
  headcount: 10001,
  countries: 7,
  averageSalaryUsd: 60263,
  medianSalaryUsd: 58940,
  totalPayrollUsd: 602688723,
};

// Germany with a spread of salaries. With the US, the country table runs from 40,000 to 140,000 USD,
// so every 1,000 USD is 1% of the bar.
const germany: LocalStats = {
  ...local('DE', 'EUR', 50000, 55995),
  medianSalary: 53576,
  minSalaryUsd: 40000,
  p25SalaryUsd: 50000,
  medianSalaryUsd: 60000,
  p75SalaryUsd: 70000,
  maxSalaryUsd: 90000,
};

describe('Insights', () => {
  let fixture: ComponentFixture<Insights>;
  let service: {
    byCountry: ReturnType<typeof vi.fn>;
    byJobTitleIn: ReturnType<typeof vi.fn>;
    byDepartment: ReturnType<typeof vi.fn>;
    summary: ReturnType<typeof vi.fn>;
  };

  function text(selector: string): string {
    const found = fixture.nativeElement.querySelector(selector) as HTMLElement | null;
    return found?.textContent?.trim() ?? '';
  }

  function germanyRow(): HTMLElement {
    const rows = [...fixture.nativeElement.querySelectorAll('#by-country tbody tr')] as HTMLElement[];
    return rows.find((tr) => tr.querySelector('.badge')?.textContent?.trim() === 'DE')!;
  }

  function choose(selector: string, value: string) {
    const select = fixture.nativeElement.querySelector(selector) as HTMLSelectElement;
    select.value = value;
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  beforeEach(async () => {
    service = {
      byCountry: vi.fn().mockReturnValue(of([germany, unitedStates])),
      byJobTitleIn: vi.fn().mockReturnValue(of([local('HR Manager', 'USD', 90000, 90000)])),
      byDepartment: vi.fn().mockReturnValue(of([engineering])),
      summary: vi.fn().mockReturnValue(of(summary)),
    };
    TestBed.configureTestingModule({
      imports: [Insights],
      providers: [provideTestCatalog(), { provide: InsightsService, useValue: service }],
    });
    fixture = TestBed.createComponent(Insights);
    fixture.detectChanges();
    await fixture.whenStable();
  });

  it('shows each country in its own currency and in USD', () => {
    // Then
    expect(service.byCountry).toHaveBeenCalledWith(undefined);
    const countries = text('#by-country tbody');
    expect(countries).toContain('Germany');
    expect(countries).toContain('€50,000');
    expect(countries).toContain('$55,995');
  });

  it('compares one job title across countries', () => {
    // When
    choose('select[name=compareJobTitle]', 'HR Manager');

    // Then
    expect(service.byCountry).toHaveBeenLastCalledWith('HR Manager');
  });

  it('shows the job titles of the first country when it opens, and of the one chosen', () => {
    // Given
    const first = service.byJobTitleIn.mock.calls[0]?.[0];

    // When
    choose('select[name=country]', 'DE');

    // Then
    expect(first).toBe('US');
    expect(service.byJobTitleIn).toHaveBeenLastCalledWith('DE');
    expect(text('#by-job-title tbody')).toContain('HR Manager');
  });

  it('shows the departments in USD', () => {
    // Then
    const departments = text('#by-department tbody');
    expect(departments).toContain('Engineering');
    expect(departments).toContain('3,752');
    expect(departments).toContain('$82,137');
  });

  it('shows the company KPIs and the largest market', () => {
    // Then
    expect(text('.page-title h2')).toBe('Insights');
    expect(text('[data-kpi=headcount]')).toContain('10,001');
    expect(text('[data-kpi=payroll]')).toContain('$602,688,723');
    expect(text('[data-kpi=median]')).toContain('$58,940');
    expect(text('[data-kpi=median]')).toContain('average $60,263');
    expect(text('[data-kpi=largest]')).toContain('United States');
    expect(text('[data-kpi=largest]')).toContain('2,480');
  });

  it('keeps the largest market of the whole company while one job title is compared', () => {
    // Given
    service.byCountry.mockReturnValue(of([{ ...local('DE', 'EUR', 1, 1), headcount: 9 }]));

    // When
    choose('select[name=compareJobTitle]', 'HR Manager');

    // Then
    expect(text('[data-kpi=largest]')).toContain('United States');
  });

  it('closes the country table with the company total', () => {
    // Then
    const total = text('#by-country tfoot');
    expect(total).toContain('10,001');
    expect(total).toContain('$60,263');
    expect(total).toContain('$602.7M');
  });

  it('shows the department of each job title', () => {
    // Then
    expect(text('#by-job-title tbody td.department')).toBe('Human Resources');
  });

  it('closes the job titles with the total of their country', () => {
    // Then
    const total = text('#by-job-title tfoot');
    expect(total).toContain('United States');
    expect(total).toContain('2,480');
    expect(total).toContain('$104,545');
  });

  it('shows the share of the company payroll each department takes', () => {
    // Then: 308,178,714 of 602,688,723
    expect(text('#by-department tbody')).toContain('51.1%');
  });

  it('puts USD on top and the local amount underneath, like the employee list', () => {
    // Then
    const rows = [...fixture.nativeElement.querySelectorAll('#by-country tbody tr')] as HTMLElement[];
    const germany = rows.find((row) => row.querySelector('.badge')?.textContent?.trim() === 'DE')!;
    const average = germany.querySelector('td.average') as HTMLElement;
    const lines = [...average.querySelectorAll('span')].map((span) => span.textContent?.trim());
    expect(lines).toEqual(['$55,995', '€50,000']);
  });

  it('shows the median of each country, USD on top', () => {
    // Then
    const median = germanyRow().querySelector('td.median') as HTMLElement;
    const lines = [...median.querySelectorAll('span')].map((span) => span.textContent?.trim());
    expect(lines).toEqual(['$60,000', '€53,576']);
  });

  it('draws the range of each country on a scale shared by the whole table', () => {
    // Then: 40,000 USD is the left edge and 140,000 the right one
    const range = germanyRow().querySelector('td .range') as HTMLElement;
    const style = (part: string) => (range.querySelector(`.${part}`) as HTMLElement).style;
    expect([style('whisker').left, style('whisker').width]).toEqual(['0%', '50%']);
    expect([style('box').left, style('box').width]).toEqual(['10%', '20%']);
    expect(style('median').left).toBe('20%');
  });

  it('writes each range in short form, with its middle half underneath, readable without the mouse', () => {
    // Then
    const cell = germanyRow().querySelector('td.range-cell') as HTMLElement;
    expect(cell.querySelector('.extremes')?.textContent?.trim()).toBe('$40K – $90K');
    expect(cell.querySelector('.middle')?.textContent?.trim()).toBe('Middle 50%: $50K – $70K');
  });

  it('gives the exact figures of a range to screen readers and on hover', () => {
    // Then
    const range = germanyRow().querySelector('td .range') as HTMLElement;
    const label = 'Min $40,000 · 25th percentile $50,000 · median $60,000 · 75th percentile $70,000 · max $90,000';
    expect(range.getAttribute('aria-label')).toBe(label);
    expect(range.getAttribute('title')).toBe(label);
  });

  it('shows the median and the range of each department in USD', () => {
    // Then
    expect(text('#by-department tbody td.median')).toBe('$74,480');
    expect(fixture.nativeElement.querySelector('#by-department tbody td .range')).not.toBeNull();
  });

  it('closes the tables with the company median', () => {
    // Then
    expect(text('#by-country tfoot')).toContain('$58,940');
    expect(text('#by-department tfoot')).toContain('$58,940');
  });

  it('lists the countries with the most employees first', () => {
    // Then: the service answers Germany (1 employee) before the United States (2,480)
    const countries = [...fixture.nativeElement.querySelectorAll('#by-country tbody tr')].map(
      (row: HTMLElement) => row.querySelector('.badge')?.textContent?.trim(),
    );
    expect(countries).toEqual(['US', 'DE']);
  });

  it('shows payroll in short form, in USD and in local currency', () => {
    // Given: India's payroll, 5,326,031,100 INR or 56,099,086 USD
    service.byCountry.mockReturnValue(
      of([{ ...local('IN', 'INR', 1, 1), totalPayroll: 5326031100, totalPayrollUsd: 56099086 }]),
    );

    // When
    choose('select[name=compareJobTitle]', '');

    // Then
    expect(text('#by-country tbody td.payroll .usd')).toBe('$56.1M');
    expect(text('#by-country tbody td.payroll .local')).toBe('₹5.33B');
  });
});
