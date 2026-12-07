import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';

import { provideTestAuth, VIEWER } from '../auth/auth.testing';
import { provideTestCatalog } from '../catalog/catalog.testing';
import { LocalStats } from '../insights/insights.model';
import { InsightsService } from '../insights/insights.service';
import { EmployeeDetail } from './employee-detail';
import { Employee, SalaryChange } from './employee.model';
import { EmployeeService } from './employee.service';

const ana: Employee = {
  id: 7,
  fullName: 'Ana Lopez',
  email: 'ana.lopez@acme.com',
  jobTitle: 'Software Engineer',
  department: 'Engineering',
  countryCode: 'DE',
  currency: 'EUR',
  annualSalary: 45000,
  annualSalaryUsd: 50396,
  hireDate: '2021-03-15',
};

// Software Engineers in Germany: Ana earns 45,000 against an average of 50,000, 10% below
const softwareEngineersInGermany: LocalStats = {
  name: 'Software Engineer',
  currency: 'EUR',
  headcount: 3,
  minSalary: 40000,
  maxSalary: 60000,
  averageSalary: 50000,
  p25Salary: 45000,
  medianSalary: 50000,
  p75Salary: 55000,
  totalPayroll: 150000,
  minSalaryUsd: 44796,
  maxSalaryUsd: 67194,
  averageSalaryUsd: 55995,
  p25SalaryUsd: 50396,
  medianSalaryUsd: 55995,
  p75SalaryUsd: 61595,
  totalPayrollUsd: 167985,
};

// A raise in 2026 on top of the salary she was hired with
const HISTORY: SalaryChange[] = [
  { annualSalary: 50000, currency: 'EUR', changedAt: '2026-12-01T10:15:00Z', changedBy: 'hr-manager' },
  { annualSalary: 45000, currency: 'EUR', changedAt: '2024-01-15T00:00:00Z', changedBy: 'initial load' },
];

describe('EmployeeDetail', () => {
  let fixture: ComponentFixture<EmployeeDetail>;
  let byJobTitleIn: ReturnType<typeof vi.fn>;
  let salaryHistory: ReturnType<typeof vi.fn>;

  function text(selector: string): string {
    const found = fixture.nativeElement.querySelector(selector) as HTMLElement | null;
    return found?.textContent?.replace(/\s+/g, ' ').trim() ?? '';
  }

  function click(selector: string) {
    (fixture.nativeElement.querySelector(selector) as HTMLElement | null)?.click();
    fixture.detectChanges();
  }

  beforeEach(async () => {
    salaryHistory = vi.fn().mockReturnValue(of(HISTORY));
    byJobTitleIn = vi.fn().mockReturnValue(
      of([{ ...softwareEngineersInGermany, name: 'HR Manager' }, softwareEngineersInGermany]),
    );
    TestBed.configureTestingModule({
      imports: [EmployeeDetail],
      providers: [
        provideRouter([]),
        provideTestCatalog(),
        provideTestAuth(),
        { provide: InsightsService, useValue: { byJobTitleIn } },
        { provide: EmployeeService, useValue: { salaryHistory } },
      ],
    });
    fixture = TestBed.createComponent(EmployeeDetail);
    fixture.componentRef.setInput('employee', ana);
    fixture.detectChanges();
    await fixture.whenStable();
  });

  it('lists the salary history, newest first, with the change and who made it', () => {
    // Then
    expect(salaryHistory).toHaveBeenCalledWith(ana.id);
    const rows = [...fixture.nativeElement.querySelectorAll('.history li')].map((row: HTMLElement) =>
      row.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(rows).toHaveLength(2);
    expect(rows[0]).toContain('€50,000');
    expect(rows[0]).toContain('+11.1%');
    expect(rows[0]).toContain('hr-manager');
    expect(rows[0]).toContain('Dec 1, 2026');
    expect(rows[1]).toContain('€45,000');
    expect(rows[1]).toContain('Starting salary');
  });

  it('does not compare two salaries in different currencies', async () => {
    // Given: moved from Spain to the United Kingdom
    salaryHistory.mockReturnValue(
      of([{ ...HISTORY[0], currency: 'GBP', annualSalary: 45000 }, HISTORY[1]]),
    );

    // When: the panel opens for another employee
    fixture.componentRef.setInput('employee', { ...ana, id: ana.id + 1 });
    fixture.detectChanges();
    await fixture.whenStable();

    // Then
    const newest = fixture.nativeElement.querySelector('.history li') as HTMLElement;
    expect(newest.textContent).toContain('£45,000');
    expect(newest.textContent).toContain('New currency');
    expect(newest.textContent).not.toContain('%');
  });

  it('offers the HR manager to edit and remove', () => {
    // Then
    expect(fixture.nativeElement.querySelector('a[name=edit]')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('button[name=remove]')).not.toBeNull();
  });

  it('only shows the figures to a viewer, with nothing to edit or remove', async () => {
    // Given
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      imports: [EmployeeDetail],
      providers: [
        provideRouter([]),
        provideTestCatalog(),
        provideTestAuth(VIEWER),
        { provide: InsightsService, useValue: { byJobTitleIn } },
        { provide: EmployeeService, useValue: { salaryHistory } },
      ],
    });

    // When
    fixture = TestBed.createComponent(EmployeeDetail);
    fixture.componentRef.setInput('employee', ana);
    fixture.detectChanges();
    await fixture.whenStable();

    // Then
    expect(text('.salary')).toContain('$50,396');
    expect(fixture.nativeElement.querySelector('a[name=edit]')).toBeNull();
    expect(fixture.nativeElement.querySelector('button[name=remove]')).toBeNull();
  });

  it('shows who the employee is and their salary in USD and in local currency', () => {
    // Then
    expect(text('.panel-header')).toContain('Ana Lopez');
    expect(text('.panel-header')).toContain('Software Engineer · Engineering');
    expect(text('.salary')).toContain('$50,396');
    expect(text('.salary')).toContain('€45,000 in local currency');
  });

  it('compares the salary with everyone in the same job title and country', () => {
    // Then
    expect(byJobTitleIn).toHaveBeenCalledWith('DE');
    const comparison = text('.comparison');
    expect(comparison).toContain('10% below the average');
    expect(comparison).toContain('Compared with every Software Engineer in Germany');
    expect(text('.comparison .lowest')).toContain('$44,796');
    expect(text('.comparison .average')).toContain('$55,995');
    expect(text('.comparison .highest')).toContain('$67,194');
  });

  it('asks before removing the employee', () => {
    // Given
    const removed = vi.fn();
    fixture.componentInstance.removed.subscribe(removed);

    // When
    click('button[name=remove]');
    const askedFirst = removed.mock.calls.length === 0 && text('.panel-footer').includes('Remove Ana Lopez?');
    click('button[name=confirm-remove]');

    // Then
    expect(askedFirst).toBe(true);
    expect(removed).toHaveBeenCalledWith(7);
  });

  it('links to the form to edit the details', () => {
    // Then
    const edit = fixture.nativeElement.querySelector('a[name=edit]') as HTMLAnchorElement | null;
    expect(edit?.getAttribute('href')).toBe('/employees/7/edit');
  });

  it('closes with the close button', () => {
    // Given
    const closed = vi.fn();
    fixture.componentInstance.closed.subscribe(closed);

    // When
    click('button[name=close]');

    // Then
    expect(closed).toHaveBeenCalled();
  });
});
