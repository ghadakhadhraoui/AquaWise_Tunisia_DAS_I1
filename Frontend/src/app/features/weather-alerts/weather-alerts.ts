import { DatePipe } from '@angular/common';
import { Component, computed, effect, ElementRef, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { chosenPlot, selectPlot } from '../../core/farm-api';
import { account, token } from '../../core/login';
import { MONTHS } from '../../core/season-api';
import { SOIL_TEXTURES } from '../environment';
import { BarChart } from '../../shared/bar-chart';
import { ConfirmService } from '../../shared/confirm';
import { Icon, IconName } from '../../shared/icon';
import { Card, Heading } from '../../shared/presentation';
import { SignIn } from '../../shared/sign-in';
import { Tab, Tabs } from '../../shared/tabs';

type WeatherMetric =
  | 'TEMPERATURE_C'
  | 'DAILY_MAX_TEMPERATURE_C'
  | 'DAILY_RAIN_MM'
  | 'WIND_SPEED_KMH'
  | 'HUMIDITY_PERCENT'
  | 'ET0_MM';
interface FarmReference {
  id: string;
  plotId: string;
  name: string;
  location: string;
  latitude: number;
  longitude: number;
  demoData: boolean;
}
interface AlertRule {
  id: string;
  farmId: string;
  plotId: string;
  name: string;
  metric: WeatherMetric;
  operator: string;
  threshold: number;
  enabled: boolean;
  version: number;
  createdAt: string;
  updatedAt: string;
}
interface EnvironmentalAlert {
  id: string;
  ruleId: string;
  ruleName: string;
  metric: string;
  observedValue: number;
  threshold: number;
  operator: string;
  unit: string;
  message: string;
  status: 'ACTIVE' | 'ACKNOWLEDGED' | 'RESOLVED';
  triggeredAt: string;
  resolvedAt: string | null;
  resolutionReason: string | null;
  source: string;
  sourceTimestamp: string;
}
interface EnvironmentNotification {
  id: string;
  alertId: string;
  farmId: string;
  title: string;
  message: string;
  createdAt: string;
  read: boolean;
}

interface PlotEnvironment {
  plotId: string;
  demoData: boolean;
  notice: string;
  weatherSnapshot: {
    fetchedAt: string;
    et0Mm: number | null;
    provider: string;
    temperatureC: number | null;
    dailyMaximumTemperatureC: number | null;
    dailyRainMm: number | null;
    windSpeedKmh: number | null;
    humidityPercent: number | null;
    weatherDate: string | null;
  };
  climateSummary: {
    month: number;
    rainMm: number | null;
    source: string;
    sourceTimestamp: string | null;
  };
  soilObservation: {
    texture: string | null;
    pH: number | null;
    source: string;
    sourceTimestamp: string | null;
    clayPercent: number | null;
    sandPercent: number | null;
    dataKind: string;
  };
}

type ForecastAlertType = 'HIGH_TEMPERATURE' | 'HEAVY_RAINFALL' | 'PROLONGED_DRY_WEATHER';
interface ForecastAlert {
  id: string;
  name: string;
  type: ForecastAlertType;
  threshold: number;
  enabled: boolean;
  version: number;
}
interface RiskResult {
  alertId: string;
  status: 'DISABLED' | 'RISK' | 'CLEAR' | 'UNKNOWN';
  matches: { forecastStart: string; forecastEnd: string }[];
}
interface RiskReport {
  forecast: FarmForecast;
  notificationsCreated: number;
  results: RiskResult[];
}
interface Climate {
  provider: string;
  fromYear: number;
  toYear: number;
  demoData: boolean;
  months: {
    month: number;
    et0LowMm: number | null;
    et0TypicalMm: number | null;
    et0HighMm: number | null;
    rainTypicalMm: number | null;
  }[];
}
interface FarmForecast {
  provider: string;
  fetchedAt: string;
  stale: boolean;
  demoData: boolean;
  days: {
    date: string;
    et0Mm: number | null;
    rainMm: number | null;
    temperatureC: number | null;
  }[];
}

const SECTIONS = ['overview', 'rules', 'forecast', 'alerts', 'notifications'];
/** Sections of the older workspace that are now pages of their own. */
const MOVED: Record<string, string> = {
  farms: '/my-farm',
  crops: '/crop-advisor',
  water: '/water-planner',
  journal: '/irrigation-journal',
};

/** Weather conditions, forecast alerts and notifications of one plot (MS2). The section is in the address: #rules. */
@Component({
  imports: [Card, Heading, Tabs, BarChart, Icon, SignIn, DatePipe, FormsModule, RouterLink],
  templateUrl: './weather-alerts.html',
  styleUrl: './weather-alerts.css',
})
export class WeatherAlerts {
  private readonly router = inject(Router);
  private readonly confirm = inject(ConfirmService);
  readonly account = account;
  readonly texture = SOIL_TEXTURES;
  readonly conditionSearch = signal('');
  readonly conditionFilter = signal('all');
  readonly ruleValidation = signal('');
  private toastTimer: ReturnType<typeof setTimeout> | undefined;
  readonly farms = signal<FarmReference[]>([]);
  readonly selectedFarmId = signal('');
  readonly tabs = computed<Tab[]>(() => [
    { id: 'overview', label: 'Overview' },
    { id: 'rules', label: 'Conditions', count: this.rules().length },
    { id: 'forecast', label: 'Forecast alerts', count: this.forecastAlerts().length },
    { id: 'alerts', label: 'History' },
    { id: 'notifications', label: 'Notifications', count: this.unreadCount() || null },
  ]);
  readonly metricOptions: {
    key: WeatherMetric;
    label: string;
    unit: string;
    min: number;
    max: number;
  }[] = [
    { key: 'TEMPERATURE_C', label: 'Snapshot temperature', unit: '°C', min: -20, max: 60 },
    {
      key: 'DAILY_MAX_TEMPERATURE_C',
      label: 'Daily maximum temperature',
      unit: '°C',
      min: -20,
      max: 60,
    },
    { key: 'DAILY_RAIN_MM', label: 'Daily rainfall', unit: 'mm/day', min: 0, max: 500 },
    { key: 'WIND_SPEED_KMH', label: 'Wind speed', unit: 'km/h', min: 0, max: 300 },
    { key: 'HUMIDITY_PERCENT', label: 'Humidity', unit: '%', min: 0, max: 100 },
    { key: 'ET0_MM', label: 'Reference evapotranspiration (ET0)', unit: 'mm', min: 0, max: 999999 },
  ];
  selectedFarm(): FarmReference | undefined {
    return this.farms().find((farm) => farm.id === this.selectedFarmId());
  }
  metricInfo() {
    return (
      this.metricOptions.find((metric) => metric.key === this.ruleForm.metric) ??
      this.metricOptions[0]
    );
  }
  metricLabel(key: string): string {
    const metric = this.metricOptions.find((item) => item.key === key);
    return metric ? `${metric.label} (${metric.unit})` : key;
  }
  metricUnit(key: string): string {
    return this.metricOptions.find((item) => item.key === key)?.unit ?? '';
  }
  observedMetricValue(key: string): number | null {
    const weather = this.environment()?.weatherSnapshot;
    if (!weather) return null;
    return (
      (
        {
          TEMPERATURE_C: weather.temperatureC,
          DAILY_MAX_TEMPERATURE_C: weather.dailyMaximumTemperatureC,
          DAILY_RAIN_MM: weather.dailyRainMm,
          WIND_SPEED_KMH: weather.windSpeedKmh,
          HUMIDITY_PERCENT: weather.humidityPercent,
          ET0_MM: weather.et0Mm,
        } as Record<string, number | null>
      )[key] ?? null
    );
  }
  ruleAlertState(rule: AlertRule): string {
    if (!rule.enabled) return 'Disabled';
    const alert = this.alerts().find(
      (item) => item.ruleId === rule.id && item.status !== 'RESOLVED',
    );
    return alert
      ? alert.status === 'ACKNOWLEDGED'
        ? 'Alert acknowledged'
        : 'Alert active'
      : 'No active alert';
  }
  private conditionResult(rule: AlertRule, previousAlertIds: Set<string>): string {
    if (!rule.enabled) return 'Condition saved and disabled. It will not generate notifications.';
    const alert = this.alerts().find(
      (item) => item.ruleId === rule.id && item.status !== 'RESOLVED',
    );
    if (alert)
      return previousAlertIds.has(alert.id)
        ? 'Condition matches. Its alert is already active; no duplicate notification was created.'
        : 'Condition matched! A new alert and notification were created. They are in Notifications.';
    const value = this.observedMetricValue(rule.metric);
    return value === null
      ? 'Condition saved. This weather value is unavailable, so it could not be evaluated.'
      : `Saved and checked. No active alert: observed ${this.metricLabel(rule.metric)} is ${value}; your condition is ${this.operatorLabel(rule.operator)} ${rule.threshold} ${this.metricUnit(rule.metric)}.`;
  }
  operatorLabel(key: string): string {
    return (
      ({ GT: '>', GTE: '≥', LT: '<', LTE: '≤', EQ: '=' } as Record<string, string>)[key] ?? key
    );
  }
  readonly environment = signal<PlotEnvironment | null>(null);
  readonly environmentLoading = signal(false);
  readonly environmentError = signal('');
  private environmentRequest = 0;
  readonly forecast = signal<FarmForecast | null>(null);
  readonly forecastLoading = signal(false);
  readonly forecastError = signal('');
  private forecastRequest = 0;
  readonly tab = signal('overview');
  readonly rules = signal<AlertRule[]>([]);
  readonly alerts = signal<EnvironmentalAlert[]>([]);
  readonly notifications = signal<EnvironmentNotification[]>([]);
  readonly unreadCount = signal(0);
  readonly managementError = signal('');
  readonly actionMessage = signal('');
  readonly busy = signal(false);
  readonly managementLoading = signal(false);
  readonly showRuleForm = signal(false);
  readonly unreadOnly = signal(false);
  editingRule: AlertRule | null = null;
  ruleForm = this.emptyRule();
  private managementRequest = 0;

  private emptyRule() {
    return {
      name: '',
      metric: 'TEMPERATURE_C' as WeatherMetric,
      operator: 'GTE',
      threshold: null as number | null,
      enabled: true,
    };
  }
  activeAlerts(): EnvironmentalAlert[] {
    return this.alerts().filter((item) => item.status !== 'RESOLVED');
  }
  visibleNotifications(): EnvironmentNotification[] {
    return this.notifications().filter((item) => !this.unreadOnly() || !item.read);
  }
  filteredRules(): AlertRule[] {
    const query = this.conditionSearch().trim().toLowerCase();
    return this.rules().filter(
      (rule) =>
        (!query || `${rule.name} ${this.metricLabel(rule.metric)}`.toLowerCase().includes(query)) &&
        (this.conditionFilter() === 'all' ||
          rule.enabled === (this.conditionFilter() === 'enabled')),
    );
  }
  setSection(section: string): void {
    void this.router.navigate([], {
      fragment: section === 'overview' ? undefined : section,
      replaceUrl: true,
    });
  }
  monthName(month: number): string {
    return new Date(Date.UTC(2000, month - 1, 1)).toLocaleString('en', {
      month: 'long',
      timeZone: 'UTC',
    });
  }
  weatherDay(day: string | null): string {
    return day
      ? new Date(day + 'T00:00:00Z').toLocaleDateString('en-GB', {
          weekday: 'long',
          day: 'numeric',
          month: 'long',
          year: 'numeric',
          timeZone: 'UTC',
        })
      : 'Date unavailable';
  }
  metricIcon(metric: string): IconName {
    return (
      (
        {
          TEMPERATURE_C: 'thermometer',
          DAILY_MAX_TEMPERATURE_C: 'sun',
          DAILY_RAIN_MM: 'rain',
          WIND_SPEED_KMH: 'wind',
          HUMIDITY_PERCENT: 'drop',
          ET0_MM: 'water',
        } as Record<string, IconName>
      )[metric] ?? 'weather'
    );
  }
  conditionPreview(): string {
    const phrase =
      (
        { GT: 'exceeds', GTE: 'is at least', LT: 'falls below', LTE: 'is at most' } as Record<
          string,
          string
        >
      )[this.ruleForm.operator] ?? 'matches';
    return `Notify me when ${this.metricInfo().label.toLowerCase()} ${phrase} ${this.ruleForm.threshold ?? '…'} ${this.metricInfo().unit}.`;
  }
  notificationResolved(item: EnvironmentNotification): boolean {
    return this.alerts().some((alert) => alert.id === item.alertId && alert.status === 'RESOLVED');
  }
  private focusField(id: string): void {
    setTimeout(() => document.getElementById(id)?.focus());
  }
  closeRuleForm(): void {
    if (this.busy()) return;
    this.showRuleForm.set(false);
    this.ruleValidation.set('');
  }
  async askDelete(
    kind: 'rule' | 'notification' | 'forecast',
    id: string,
    name: string,
  ): Promise<void> {
    const text =
      kind === 'rule'
        ? 'The condition is removed. Its alert history and its notifications are kept.'
        : kind === 'forecast'
          ? 'It is no longer checked. Notifications you already received are kept.'
          : 'The notification is removed. Its alert history is kept.';
    const what =
      kind === 'rule' ? 'condition' : kind === 'forecast' ? 'forecast alert' : 'notification';
    if (
      await this.confirm.ask({
        title: `Delete “${name}”?`,
        text,
        action: 'Delete ' + what,
        danger: true,
      })
    )
      await this.remove(kind, id);
  }
  newRule(): void {
    this.editingRule = null;
    this.ruleForm = this.emptyRule();
    this.ruleValidation.set('');
    this.showRuleForm.set(true);
    this.managementError.set('');
    this.focusField('condition-name');
  }
  async editRule(rule: AlertRule): Promise<void> {
    const farmId = this.selectedFarmId();
    try {
      const saved = await this.api<AlertRule>(`/farms/${farmId}/conditions/${rule.id}`);
      if (farmId !== this.selectedFarmId()) return;
      this.editingRule = saved;
      this.ruleForm = {
        name: saved.name,
        metric: saved.metric,
        operator: saved.operator,
        threshold: saved.threshold,
        enabled: saved.enabled,
      };
      this.showRuleForm.set(true);
      this.ruleValidation.set('');
      this.focusField('condition-name');
    } catch (error) {
      this.managementError.set(
        error instanceof Error ? error.message : 'Unable to retrieve this condition.',
      );
    }
  }
  private async api<T>(path: string, method = 'GET', body?: unknown): Promise<T> {
    const response = await this.gateway(`/api/ms2/api/v1/environment${path}`, {
      method,
      cache: 'no-store',
      signal: AbortSignal.timeout(10000),
      ...(body === undefined
        ? {}
        : { headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }),
    });
    if (!response.ok) {
      const problem = await response.json().catch(() => ({}));
      throw new Error(
        problem.detail ||
          (response.status === 409
            ? 'This rule changed. Reload before editing.'
            : `Request failed (HTTP ${response.status}). Try again in a moment.`),
      );
    }
    return response.status === 204 ? (undefined as T) : ((await response.json()) as T);
  }
  /** The newest reading of the lists. An older one gives up, so whoever needs the lists waits for this one. */
  private newestReading: Promise<void> = Promise.resolve();
  loadManagement(farmId = this.selectedFarmId()): Promise<void> {
    return (this.newestReading = this.readManagement(farmId));
  }
  private async readManagement(farmId: string): Promise<void> {
    const request = ++this.managementRequest;
    this.managementLoading.set(true);
    this.managementError.set('');
    try {
      const query = `?farmId=${encodeURIComponent(farmId)}`;
      const [rules, alerts, notifications, count, forecastAlerts] = await Promise.all([
        this.api<AlertRule[]>(`/farms/${farmId}/conditions`),
        this.api<EnvironmentalAlert[]>(`/farms/${farmId}/alerts`),
        this.api<EnvironmentNotification[]>(`/notifications${query}`),
        this.api<{ count: number }>(`/notifications/unread-count${query}`),
        this.api<ForecastAlert[]>(`/farms/${farmId}/forecast-alerts`),
      ]);
      if (request === this.managementRequest && farmId === this.selectedFarmId()) {
        this.rules.set(rules);
        this.alerts.set(alerts);
        this.notifications.set(notifications);
        this.unreadCount.set(count.count);
        this.forecastAlerts.set(forecastAlerts);
      }
    } catch (error) {
      if (request === this.managementRequest)
        this.managementError.set(
          error instanceof Error ? error.message : 'Could not load workspace data.',
        );
    } finally {
      if (request === this.managementRequest) this.managementLoading.set(false);
    }
  }
  private async action(
    work: () => Promise<unknown>,
    message: string | (() => string),
  ): Promise<void> {
    if (this.busy() || !this.selectedFarmId()) return;
    const farmId = this.selectedFarmId();
    this.busy.set(true);
    this.managementError.set('');
    this.actionMessage.set('');
    try {
      await work();
      if (farmId === this.selectedFarmId()) {
        await this.loadManagement(farmId);
        await this.newestReading; // The page can be reading the lists too, for example just after it opened.
        if (this.managementError()) return;
        this.actionMessage.set(typeof message === 'function' ? message() : message);
        clearTimeout(this.toastTimer);
        this.toastTimer = setTimeout(() => this.actionMessage.set(''), 6500);
      }
    } catch (error) {
      this.managementError.set(
        error instanceof Error ? error.message : 'Request unavailable. Please retry.',
      );
    } finally {
      this.busy.set(false);
    }
  }
  async saveRule(): Promise<void> {
    this.ruleValidation.set('');
    const value = this.ruleForm.threshold;
    if (
      !this.ruleForm.name.trim() ||
      this.ruleForm.name.trim().length > 80 ||
      value === null ||
      !Number.isFinite(value) ||
      value < this.metricInfo().min ||
      value > this.metricInfo().max ||
      Math.abs(value * 1000 - Math.round(value * 1000)) > 0.000001
    ) {
      this.ruleValidation.set(
        `Enter a condition name (1–80 characters) and a threshold between ${this.metricInfo().min} and ${this.metricInfo().max} ${this.metricInfo().unit}, with at most 3 decimals.`,
      );
      return;
    }
    const editing = this.editingRule;
    const body = { ...this.ruleForm, name: this.ruleForm.name.trim(), version: editing?.version };
    const previousAlertIds = new Set(this.alerts().map((alert) => alert.id));
    let saved: AlertRule | null = null;
    await this.action(
      async () => {
        saved = await this.api<AlertRule>(
          `/farms/${this.selectedFarmId()}/conditions${editing ? '/' + editing.id : ''}`,
          editing ? 'PUT' : 'POST',
          body,
        );
        this.editingRule = saved;
        this.showRuleForm.set(false);
        try {
          await this.api(`/farms/${this.selectedFarmId()}/evaluate`, 'POST');
        } catch {
          await this.loadManagement();
          throw new Error(
            'Your condition was saved, but weather could not be checked. Use Check weather now to retry.',
          );
        }
      },
      () => this.conditionResult(saved!, previousAlertIds),
    );
  }
  async toggleRule(rule: AlertRule): Promise<void> {
    const previousAlertIds = new Set(this.alerts().map((alert) => alert.id));
    let saved: AlertRule | null = null;
    await this.action(
      async () => {
        saved = await this.api<AlertRule>(
          `/farms/${this.selectedFarmId()}/conditions/${rule.id}`,
          'PUT',
          { ...rule, enabled: !rule.enabled },
        );
        if (saved.enabled) {
          try {
            await this.api(`/farms/${this.selectedFarmId()}/evaluate`, 'POST');
          } catch {
            await this.loadManagement();
            throw new Error(
              'Condition enabled, but weather could not be checked. Use Check weather now to retry.',
            );
          }
        }
      },
      () => this.conditionResult(saved!, previousAlertIds),
    );
  }
  async evaluate(): Promise<void> {
    let summary = '';
    await this.action(
      async () => {
        const result = await this.api<{
          generated: number;
          resolved: number;
          skippedMissing: number;
        }>(`/farms/${this.selectedFarmId()}/evaluate`, 'POST');
        summary = `Weather checked: ${result.generated} new alert(s) and notification(s), ${result.resolved} resolved. Existing active alerts are not duplicated.${result.skippedMissing ? ' Some conditions could not be checked because observations are missing.' : ''}`;
      },
      () => summary,
    );
  }
  async acknowledge(id: string): Promise<void> {
    await this.action(() => this.api(`/alerts/${id}/acknowledge`, 'PATCH'), 'Alert acknowledged.');
  }
  async markRead(id: string): Promise<void> {
    await this.action(
      () => this.api(`/notifications/${id}/read`, 'PATCH'),
      'Notification marked as read.',
    );
  }
  async markAllRead(): Promise<void> {
    await this.action(
      () => this.api(`/notifications/read-all?farmId=${this.selectedFarmId()}`, 'PATCH'),
      'All notifications for this farm marked as read.',
    );
  }
  private async remove(kind: 'rule' | 'notification' | 'forecast', id: string): Promise<void> {
    const farm = `/farms/${this.selectedFarmId()}`;
    await this.action(
      () =>
        this.api(
          kind === 'rule'
            ? `${farm}/conditions/${id}`
            : kind === 'forecast'
              ? `${farm}/forecast-alerts/${id}`
              : `/notifications/${id}`,
          'DELETE',
        ),
      kind === 'rule'
        ? 'Condition deleted. Its alerts and notifications are kept.'
        : kind === 'forecast'
          ? 'Forecast alert deleted.'
          : 'Notification deleted.',
    );
  }

  private readonly ruleDialog = viewChild<ElementRef<HTMLDialogElement>>('ruleDialog');
  private readonly forecastDialog = viewChild<ElementRef<HTMLDialogElement>>('forecastDialog');

  constructor() {
    // A native dialog keeps the focus inside and makes the rest of the page inactive.
    effect(() => {
      for (const dialog of [this.ruleDialog(), this.forecastDialog()]) {
        if (dialog && !dialog.nativeElement.open) dialog.nativeElement.showModal();
      }
    });
    inject(ActivatedRoute)
      .fragment.pipe(takeUntilDestroyed())
      .subscribe((fragment) => {
        if (fragment && MOVED[fragment]) void this.router.navigateByUrl(MOVED[fragment]);
        else this.tab.set(fragment && SECTIONS.includes(fragment) ? fragment : 'overview');
      });
    if (account()) void this.loadEnvironment();
  }

  selectFarm(farmId: string): void {
    selectPlot(farmId);
    this.selectedFarmId.set(farmId);
    ++this.managementRequest;
    this.rules.set([]);
    this.alerts.set([]);
    this.notifications.set([]);
    this.unreadCount.set(0);
    this.forecastAlerts.set([]);
    this.riskReport.set(null);
    this.showForecastForm.set(false);
    this.showRuleForm.set(false);
    this.actionMessage.set('');
    this.managementError.set('');
    this.conditionSearch.set('');
    this.conditionFilter.set('all');
    this.ruleValidation.set('');
    void this.loadEnvironment();
  }

  async loadEnvironment(): Promise<void> {
    const request = ++this.environmentRequest;
    this.environmentLoading.set(true);
    this.environmentError.set('');
    this.environment.set(null);
    try {
      if (!this.farms().length) {
        const farms = await this.api<FarmReference[]>('/farms');
        if (request !== this.environmentRequest) return;
        if (!farms.length)
          throw new Error('Add an active plot with coordinates in My Farm to start monitoring.');
        this.farms.set(farms);
        if (!farms.some((f) => f.id === this.selectedFarmId()))
          this.selectedFarmId.set(chosenPlot(farms));
      }
      const farmId = this.selectedFarmId();
      void this.loadRisks(farmId);
      void this.loadClimate(farmId);
      void this.loadForecast(farmId); // Separate, so the page still works when Open-Meteo is down.
      const response = await this.gateway(
        `/api/ms2/api/v1/environment/farms/${encodeURIComponent(farmId)}/weather`,
        {
          cache: 'no-store',
          signal: AbortSignal.timeout(18000), // The first climate answer reads ten past years.
        },
      );
      if (!response.ok) {
        throw new Error(
          response.status === 404
            ? 'No data was found for this farm.'
            : response.status >= 500
              ? 'The weather service does not answer. Try again in a moment.'
              : `The environmental API returned an error (HTTP ${response.status}).`,
        );
      }
      const data = (await response.json()) as PlotEnvironment;
      if (
        !data ||
        data.plotId !== this.selectedFarm()?.plotId ||
        !data.notice ||
        !data.weatherSnapshot ||
        !data.climateSummary ||
        !data.soilObservation
      ) {
        throw new Error(
          'The service returned an unexpected environmental response. Please try again.',
        );
      }
      // A slower response for a previously selected plot must not replace the current selection.
      if (request === this.environmentRequest) {
        this.environment.set(data);
        await this.loadManagement(farmId);
      }
    } catch (error) {
      if (request === this.environmentRequest) {
        this.environmentError.set(
          error instanceof TypeError || (error instanceof Error && error.name === 'TimeoutError')
            ? 'The weather service cannot be reached. Try again in a moment.'
            : error instanceof SyntaxError
              ? 'The service returned an invalid response. Please try again.'
              : error instanceof Error
                ? error.message
                : 'Unable to load environmental information.',
        );
      }
    } finally {
      if (request === this.environmentRequest) this.environmentLoading.set(false);
    }
  }

  // ---- Ten past years, month by month: the season scenarios use the same values ----
  readonly climate = signal<Climate | null>(null);
  readonly climateError = signal('');
  readonly climateGroups = computed(() =>
    (this.climate()?.months ?? []).map((month) => ({ label: MONTHS[month.month - 1] })),
  );
  readonly climateSeries = computed(() => {
    const months = this.climate()?.months ?? [];
    return [
      { name: 'Low', color: 'var(--chart-low)', values: months.map((month) => month.et0LowMm) },
      {
        name: 'Typical',
        color: 'var(--chart-typical)',
        values: months.map((month) => month.et0TypicalMm),
      },
      { name: 'High', color: 'var(--chart-high)', values: months.map((month) => month.et0HighMm) },
    ];
  });
  private async loadClimate(farmId: string): Promise<void> {
    const farm = this.selectedFarm();
    this.climate.set(null);
    this.climateError.set('');
    if (!farm) return;
    try {
      const response = await this.gateway(
        `/api/ms2/api/v1/climate/historical?lat=${farm.latitude}&lon=${farm.longitude}`,
        { signal: AbortSignal.timeout(18000) },
      );
      if (!response.ok) throw new Error();
      const climate = (await response.json()) as Climate;
      if (farmId === this.selectedFarmId()) this.climate.set(climate);
    } catch {
      if (farmId === this.selectedFarmId())
        this.climateError.set('The past years are not available right now.');
    }
  }

  async loadForecast(farmId = this.selectedFarmId()): Promise<void> {
    const request = ++this.forecastRequest;
    this.forecast.set(null);
    this.forecastError.set('');
    this.forecastLoading.set(true);
    try {
      const forecast = await this.api<FarmForecast>(
        `/farms/${encodeURIComponent(farmId)}/forecast`,
      );
      if (request === this.forecastRequest) this.forecast.set(forecast);
    } catch {
      if (request === this.forecastRequest)
        this.forecastError.set(
          'The forecast is unavailable right now. The rest of this page still works.',
        );
    } finally {
      if (request === this.forecastRequest) this.forecastLoading.set(false);
    }
  }
  forecastLabel(forecast: FarmForecast): string {
    return forecast.demoData
      ? 'Simulated forecast'
      : forecast.stale
        ? 'Saved forecast'
        : 'Forecast';
  }

  // ---- Forecast alerts: the farmer's limits, compared with the next 7 days ----
  readonly forecastAlerts = signal<ForecastAlert[]>([]);
  readonly riskReport = signal<RiskReport | null>(null);
  readonly riskError = signal('');
  readonly showForecastForm = signal(false);
  readonly forecastValidation = signal('');
  readonly alertTypes: {
    key: ForecastAlertType;
    label: string;
    unit: string;
    min: number;
    max: number;
    step: number;
    suggested: number;
    icon: IconName;
  }[] = [
    {
      key: 'HIGH_TEMPERATURE',
      label: 'High temperature',
      unit: '°C',
      min: -20,
      max: 60,
      step: 0.1,
      suggested: 35,
      icon: 'sun',
    },
    {
      key: 'HEAVY_RAINFALL',
      label: 'Heavy rain',
      unit: 'mm',
      min: 0.1,
      max: 500,
      step: 0.1,
      suggested: 20,
      icon: 'rain',
    },
    {
      key: 'PROLONGED_DRY_WEATHER',
      label: 'Dry spell',
      unit: 'days',
      min: 2,
      max: 7,
      step: 1,
      suggested: 3,
      icon: 'clock',
    },
  ];
  editingForecast: ForecastAlert | null = null;
  forecastForm = this.emptyForecastForm();
  private riskRequest = 0;

  private emptyForecastForm() {
    return {
      name: '',
      type: 'HIGH_TEMPERATURE' as ForecastAlertType,
      threshold: 35 as number | null,
      enabled: true,
    };
  }
  alertType(key: ForecastAlertType) {
    return this.alertTypes.find((type) => type.key === key) ?? this.alertTypes[0];
  }
  changeForecastType(type: ForecastAlertType): void {
    this.forecastForm.type = type;
    this.forecastForm.threshold = this.alertType(type).suggested;
  }
  alertSentence(type: ForecastAlertType, threshold: number | null): string {
    const value = threshold ?? '…';
    return {
      HIGH_TEMPERATURE: `Warn me when a day reaches ${value} °C or more.`,
      HEAVY_RAINFALL: `Warn me when a day brings ${value} mm of rain or more.`,
      PROLONGED_DRY_WEATHER: `Warn me when the next ${value} days all have less than 1 mm of rain.`,
    }[type];
  }
  risk(alert: ForecastAlert): RiskResult | undefined {
    return this.riskReport()?.results.find((result) => result.alertId === alert.id);
  }
  riskLabel(alert: ForecastAlert): string {
    if (!alert.enabled) return 'Disabled';
    const status = this.risk(alert)?.status;
    return status === 'RISK'
      ? 'Risk ahead'
      : status === 'CLEAR'
        ? 'No risk found'
        : status === 'UNKNOWN'
          ? 'Data missing'
          : 'Not checked';
  }
  riskCount(): number {
    return this.forecastAlerts().filter(
      (alert) => alert.enabled && this.risk(alert)?.status === 'RISK',
    ).length;
  }
  riskHeading(): string {
    const count = this.riskCount(),
      active = this.forecastAlerts().filter((alert) => alert.enabled);
    if (count) return `${count} risk${count === 1 ? '' : 's'} ahead`;
    if (!this.riskReport() || !active.length) return 'Your forecast alerts';
    return active.every((alert) => this.risk(alert)?.status === 'CLEAR')
      ? 'No risk found'
      : 'Some risks could not be checked';
  }
  isRiskDay(alert: ForecastAlert, date: string): boolean {
    return (
      alert.enabled &&
      !!this.risk(alert)?.matches.some(
        (match) => match.forecastStart <= date && date <= match.forecastEnd,
      )
    );
  }
  riskValue(alert: ForecastAlert, day: FarmForecast['days'][number]): string {
    const value = alert.type === 'HIGH_TEMPERATURE' ? day.temperatureC : day.rainMm;
    return value === null ? '—' : `${value}${alert.type === 'HIGH_TEMPERATURE' ? '°' : ''}`;
  }
  async loadRisks(farmId = this.selectedFarmId()): Promise<void> {
    const request = ++this.riskRequest;
    this.riskReport.set(null);
    this.riskError.set('');
    try {
      const report = await this.api<RiskReport>(`/farms/${farmId}/forecast-risks`);
      if (request === this.riskRequest) this.riskReport.set(report);
    } catch {
      if (request === this.riskRequest)
        this.riskError.set(
          'The forecast is unavailable, so risks cannot be checked. You can still manage your alerts.',
        );
    }
  }
  /** Compares every alert with the forecast; MS2 creates the notifications. */
  private async runRiskCheck(farmId: string): Promise<RiskReport> {
    const request = ++this.riskRequest;
    const report = await this.api<RiskReport>(`/farms/${farmId}/forecast-risks/check`, 'POST');
    if (request === this.riskRequest) {
      this.riskReport.set(report);
      this.riskError.set('');
    }
    return report;
  }
  async checkRisks(): Promise<void> {
    let summary = '';
    await this.action(
      async () => {
        const report = await this.runRiskCheck(this.selectedFarmId());
        const risks = report.results.filter((result) => result.status === 'RISK').length;
        summary = `Next 7 days checked: ${risks} risk${risks === 1 ? '' : 's'} found, ${report.notificationsCreated} new notification${report.notificationsCreated === 1 ? '' : 's'}.`;
      },
      () => summary,
    );
  }
  newForecastAlert(): void {
    this.editingForecast = null;
    this.forecastForm = this.emptyForecastForm();
    this.forecastValidation.set('');
    this.managementError.set('');
    this.showForecastForm.set(true);
    this.focusField('forecast-name');
  }
  editForecastAlert(alert: ForecastAlert): void {
    this.editingForecast = alert;
    this.forecastForm = {
      name: alert.name,
      type: alert.type,
      threshold: alert.threshold,
      enabled: alert.enabled,
    };
    this.forecastValidation.set('');
    this.managementError.set('');
    this.showForecastForm.set(true);
    this.focusField('forecast-name');
  }
  closeForecastForm(): void {
    if (this.busy()) return;
    this.showForecastForm.set(false);
  }
  async saveForecastAlert(): Promise<void> {
    const type = this.alertType(this.forecastForm.type),
      value = this.forecastForm.threshold,
      name = this.forecastForm.name.trim();
    const wholeDays = type.key !== 'PROLONGED_DRY_WEATHER' || Number.isInteger(value);
    if (
      !name ||
      value === null ||
      !Number.isFinite(value) ||
      value < type.min ||
      value > type.max ||
      !wholeDays
    ) {
      this.forecastValidation.set(
        `Enter a name and a limit between ${type.min} and ${type.max} ${type.unit}${wholeDays ? '' : ', in whole days'}.`,
      );
      return;
    }
    this.forecastValidation.set('');
    await this.storeForecastAlert(this.editingForecast, { ...this.forecastForm, name });
  }
  async toggleForecastAlert(alert: ForecastAlert): Promise<void> {
    await this.storeForecastAlert(alert, {
      name: alert.name,
      type: alert.type,
      threshold: alert.threshold,
      enabled: !alert.enabled,
    });
  }
  private async storeForecastAlert(
    current: ForecastAlert | null,
    form: { name: string; type: ForecastAlertType; threshold: number | null; enabled: boolean },
  ): Promise<void> {
    const farmId = this.selectedFarmId();
    let message = '';
    await this.action(
      async () => {
        const saved = await this.api<ForecastAlert>(
          `/farms/${farmId}/forecast-alerts${current ? '/' + current.id : ''}`,
          current ? 'PUT' : 'POST',
          { ...form, version: current?.version },
        );
        this.showForecastForm.set(false);
        try {
          const report = await this.runRiskCheck(farmId);
          const status = report.results.find((result) => result.alertId === saved.id)?.status;
          message = !saved.enabled
            ? 'Forecast alert saved and disabled.'
            : status === 'RISK'
              ? 'Risk ahead. See Notifications.'
              : status === 'UNKNOWN'
                ? 'Alert saved. Some forecast values are missing, so the risk is unknown.'
                : 'Alert saved. No risk found in the next 7 days.';
        } catch {
          message = 'Alert saved. The forecast is unavailable, so it will be checked later.';
        }
      },
      () => message,
    );
  }

  private gateway(path: string, options: RequestInit): Promise<Response> {
    if (!path.startsWith('/api/')) throw new Error('Expected a Gateway route');
    const headers = new Headers(options.headers);
    const access = token();
    if (access) headers.set('Authorization', 'Bearer ' + access);
    return fetch(path, { ...options, headers });
  }
}
