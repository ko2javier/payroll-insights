import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';

import { CompanySummary, LocalStats, UsdStats } from './insights.model';
import { InsightsService } from './insights.service';
import { environment } from '../../environments/environment';

const API = environment.apiUrl;

const germany: LocalStats = {
  name: 'DE',
  currency: 'EUR',
  headcount: 2,
  minSalary: 40000,
  maxSalary: 60000,
  averageSalary: 50000,
  p25Salary: 45000,
  medianSalary: 50000,
  p75Salary: 55000,
  totalPayroll: 100000,
  minSalaryUsd: 44796,
  maxSalaryUsd: 67194,
  averageSalaryUsd: 55995,
  p25SalaryUsd: 50396,
  medianSalaryUsd: 55995,
  p75SalaryUsd: 61595,
  totalPayrollUsd: 111990,
};

const engineering: UsdStats = {
  name: 'Engineering',
  headcount: 2,
  minSalaryUsd: 44796,
  maxSalaryUsd: 67194,
  averageSalaryUsd: 55995,
  p25SalaryUsd: 50396,
  medianSalaryUsd: 55995,
  p75SalaryUsd: 61595,
  totalPayrollUsd: 111990,
};

describe('InsightsService', () => {
  let service: InsightsService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(InsightsService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('gets the figures per country for every job title', () => {
    // Given
    let result: LocalStats[] | undefined;

    // When
    service.byCountry().subscribe((stats) => (result = stats));
    const request = http.expectOne((r) => r.url === `${API}/insights/countries`);
    request.flush([germany]);

    // Then
    expect(request.request.params.keys()).toEqual([]);
    expect(result).toEqual([germany]);
  });

  it('gets the figures per country for one job title', () => {
    // When
    service.byCountry('HR Manager').subscribe();
    const request = http.expectOne((r) => r.url === `${API}/insights/countries`);
    request.flush([germany]);

    // Then
    expect(request.request.params.get('jobTitle')).toBe('HR Manager');
  });

  it('gets the figures per job title within a country', () => {
    // Given
    let result: LocalStats[] | undefined;

    // When
    service.byJobTitleIn('DE').subscribe((stats) => (result = stats));
    http.expectOne(`${API}/insights/countries/DE/job-titles`).flush([germany]);

    // Then
    expect(result).toEqual([germany]);
  });

  it('gets the figures per department', () => {
    // Given
    let result: UsdStats[] | undefined;

    // When
    service.byDepartment().subscribe((stats) => (result = stats));
    http.expectOne(`${API}/insights/departments`).flush([engineering]);

    // Then
    expect(result).toEqual([engineering]);
  });

  it('gets the company summary', () => {
    // Given
    const summary = { headcount: 6, countries: 3, averageSalaryUsd: 63637, medianSalaryUsd: 62714, totalPayrollUsd: 381824 };
    let result: CompanySummary | undefined;

    // When
    service.summary().subscribe((s) => (result = s));
    http.expectOne(`${API}/insights/summary`).flush(summary);

    // Then
    expect(result).toEqual(summary);
  });
});
