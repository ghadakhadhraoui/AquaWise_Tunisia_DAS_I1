import { token } from '../core/login';
import { Component, HostListener, OnInit, signal } from '@angular/core';
import { DatePipe, NgTemplateOutlet } from '@angular/common';
import { FormsModule } from '@angular/forms';

type WeatherMetric = 'TEMPERATURE_C' | 'DAILY_MAX_TEMPERATURE_C' | 'DAILY_RAIN_MM' | 'WIND_SPEED_KMH' | 'HUMIDITY_PERCENT' | 'ET0_MM';
interface FarmReference { id: string; plotId: string; name: string; location: string; latitude: number; longitude: number; demoData: boolean; }
interface AlertRule {
  id: string; farmId: string; plotId: string; name: string; metric: WeatherMetric;
  operator: string; threshold: number; enabled: boolean; version: number;
  createdAt: string; updatedAt: string;
}
interface EnvironmentalAlert {
  id: string; ruleId: string; ruleName: string; metric: string; observedValue: number;
  threshold: number; operator: string; unit: string; message: string;
  status: 'ACTIVE' | 'ACKNOWLEDGED' | 'RESOLVED'; triggeredAt: string;
  resolvedAt: string | null; resolutionReason: string | null; source: string; sourceTimestamp: string;
}
interface EnvironmentNotification {
  id: string; alertId: string; farmId: string; title: string; message: string; createdAt: string; read: boolean;
}

const serviceNames = [
  'Farm & Plot Management',
  'Agro-Environment',
  'Crop Suitability & Seasons',
  'Water Demand Estimates',
  'Seasonal Water Budget & Supply',
  'Irrigation Journal & Analytics',
];

interface ServiceStatus {
  id: number;
  name: string;
  status: 'CHECKING' | 'ONLINE' | 'OFFLINE';
  response: string;
}

interface PlotEnvironment {
  plotId: string;
  demoData: boolean;
  notice: string;
  weatherSnapshot: { fetchedAt: string; et0Mm: number | null; provider: string;
    temperatureC: number | null; dailyMaximumTemperatureC: number | null; dailyRainMm: number | null;
    windSpeedKmh: number | null; humidityPercent: number | null; weatherDate: string | null };
  climateSummary: { month: number; rainMm: number | null; source: string; sourceTimestamp: string };
  soilObservation: { texture: string; pH: number | null; source: string; sourceTimestamp: string };
}

@Component({
  selector: 'app-root',
  imports: [DatePipe, FormsModule, NgTemplateOutlet],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App implements OnInit {
  readonly isWorkspace = signal(this.workspaceLocation());
  readonly mobileNav = signal(false);
  readonly notificationOpen = signal(false);
  readonly conditionSearch = signal('');
  readonly conditionFilter = signal('all');
  readonly ruleValidation = signal('');
  private focusReturn: HTMLElement | null = null;
  private toastTimer: ReturnType<typeof setTimeout> | undefined;
  readonly navigation = [
    { id: 'farms', label: 'My Farms', icon: 'field' },
    { id: 'overview', label: 'Environment', icon: 'leaf' },
    { id: 'crops', label: 'Crops', icon: 'sprout' },
    { id: 'water', label: 'Water Management', icon: 'drop' },
    { id: 'journal', label: 'Irrigation Journal', icon: 'journal' },
    { id: 'notifications', label: 'Notifications', icon: 'bell' },
  ];
  readonly modules = [
    { id: 1, title: 'Farm & Plot', description: 'Every farm begins with a sense of place. Organize plots and their irrigation context.', icon: 'field' },
    { id: 2, title: 'Agro-Environment', description: 'A clearer view of your plot. Explore weather, climate and soil in one workspace.', icon: 'leaf' },
    { id: 3, title: 'Crop Suitability', description: 'Connect what you grow with where you grow it. Put environmental context first.', icon: 'sprout' },
    { id: 4, title: 'Water Demand', description: 'Understand crop water needs with transparent estimates and meaningful inputs.', icon: 'drop' },
    { id: 5, title: 'Water Budget', description: 'Bring water availability and seasonal needs into the same conversation.', icon: 'layers' },
    { id: 6, title: 'Irrigation Journal', description: 'Keep the story of each irrigation. Compare planned and recorded water use.', icon: 'journal' },
  ];
  readonly services = signal<ServiceStatus[]>(
    serviceNames.map((name, index) => ({ id: index + 1, name, status: 'CHECKING', response: '' })),
  );
  readonly checking = signal(false);
  readonly farms = signal<FarmReference[]>([]);
  readonly selectedFarmId = signal('');
  readonly sections = [{ id: 'overview', label: 'My farm environment' }, { id: 'rules', label: 'Weather conditions' }, { id: 'alerts', label: 'Alert history' }, { id: 'notifications', label: 'Notifications' }];
  readonly metricOptions: { key: WeatherMetric; label: string; unit: string; min: number; max: number }[] = [
    { key: 'TEMPERATURE_C', label: 'Snapshot temperature', unit: '°C', min: -20, max: 60 },
    { key: 'DAILY_MAX_TEMPERATURE_C', label: 'Daily maximum temperature', unit: '°C', min: -20, max: 60 },
    { key: 'DAILY_RAIN_MM', label: 'Daily rainfall', unit: 'mm/day', min: 0, max: 500 },
    { key: 'WIND_SPEED_KMH', label: 'Wind speed', unit: 'km/h', min: 0, max: 300 },
    { key: 'HUMIDITY_PERCENT', label: 'Humidity', unit: '%', min: 0, max: 100 },
    { key: 'ET0_MM', label: 'Reference evapotranspiration (ET0)', unit: 'mm', min: 0, max: 999999 },
  ];
  selectedFarm(): FarmReference | undefined { return this.farms().find(farm => farm.id === this.selectedFarmId()); }
  metricInfo() { return this.metricOptions.find(metric => metric.key === this.ruleForm.metric) ?? this.metricOptions[0]; }
  metricLabel(key: string): string { const metric = this.metricOptions.find(item => item.key === key); return metric ? `${metric.label} (${metric.unit})` : key; }
  metricUnit(key: string): string { return this.metricOptions.find(item => item.key === key)?.unit ?? ''; }
  observedMetricValue(key: string): number | null {
    const weather = this.environment()?.weatherSnapshot;
    if (!weather) return null;
    return ({ TEMPERATURE_C: weather.temperatureC, DAILY_MAX_TEMPERATURE_C: weather.dailyMaximumTemperatureC,
      DAILY_RAIN_MM: weather.dailyRainMm, WIND_SPEED_KMH: weather.windSpeedKmh,
      HUMIDITY_PERCENT: weather.humidityPercent, ET0_MM: weather.et0Mm } as Record<string, number | null>)[key] ?? null;
  }
  ruleAlertState(rule: AlertRule): string {
    if (!rule.enabled) return 'Disabled';
    const alert = this.alerts().find(item => item.ruleId === rule.id && item.status !== 'RESOLVED');
    return alert ? alert.status === 'ACKNOWLEDGED' ? 'Alert acknowledged' : 'Alert active' : 'No active alert';
  }
  private conditionResult(rule: AlertRule, previousAlertIds: Set<string>): string {
    if (!rule.enabled) return 'Condition saved and disabled. It will not generate notifications.';
    const alert = this.alerts().find(item => item.ruleId === rule.id && item.status !== 'RESOLVED');
    if (alert) return previousAlertIds.has(alert.id)
      ? 'Condition matches. Its alert is already active; no duplicate notification was created.'
      : 'Condition matched! A new alert and notification were created. Open the bell to view them.';
    const value = this.observedMetricValue(rule.metric);
    return value === null ? 'Condition saved. This weather value is unavailable, so it could not be evaluated.'
      : `Saved and checked. No active alert: observed ${this.metricLabel(rule.metric)} is ${value}; your condition is ${this.operatorLabel(rule.operator)} ${rule.threshold} ${this.metricUnit(rule.metric)}.`;
  }
  operatorLabel(key: string): string { return ({ GT: '>', GTE: '≥', LT: '<', LTE: '≤', EQ: '=' } as Record<string, string>)[key] ?? key; }
  readonly environment = signal<PlotEnvironment | null>(null);
  readonly environmentLoading = signal(false);
  readonly environmentError = signal('');
  private environmentRequest = 0;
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
  readonly pendingDelete = signal<{ kind: 'rule' | 'notification'; id: string; name: string } | null>(null);
  editingRule: AlertRule | null = null;
  ruleForm = this.emptyRule();
  private managementRequest = 0;

  private emptyRule() {
    return { name: '', metric: 'TEMPERATURE_C' as WeatherMetric, operator: 'GTE', threshold: null as number | null, enabled: true };
  }
  activeAlerts(): EnvironmentalAlert[] { return this.alerts().filter(item => item.status !== 'RESOLVED'); }
  visibleNotifications(): EnvironmentNotification[] { return this.notifications().filter(item => !this.unreadOnly() || !item.read); }
  filteredRules(): AlertRule[] {
    const query = this.conditionSearch().trim().toLowerCase();
    return this.rules().filter(rule => (!query || `${rule.name} ${this.metricLabel(rule.metric)}`.toLowerCase().includes(query))
      && (this.conditionFilter() === 'all' || rule.enabled === (this.conditionFilter() === 'enabled')));
  }
  sectionTitle(): string {
    return ({ overview: 'Your farm, in focus.', rules: 'Weather conditions', alerts: 'Alert history', notifications: 'Your notification center', farms: 'My farms', crops: 'Crops', water: 'Water management', journal: 'Irrigation journal' } as Record<string, string>)[this.tab()] ?? 'Environment';
  }
  setSection(section: string): void {
    this.tab.set(section); this.mobileNav.set(false);
    window.history.replaceState(null, '', `/ms2-environment${section === 'overview' ? '' : '#' + section}`);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }
  private readSection(): void {
    const section = window.location.hash.slice(1);
    this.tab.set(['overview', 'rules', 'alerts', 'notifications', 'farms', 'crops', 'water', 'journal'].includes(section) ? section : 'overview');
  }
  monthName(month: number): string { return new Date(Date.UTC(2000, month - 1, 1)).toLocaleString('en', { month: 'long', timeZone: 'UTC' }); }
  weatherDay(day: string | null): string {
    return day ? new Date(day + 'T00:00:00Z').toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' }) : 'Date unavailable';
  }
  metricIcon(metric: string): string { return ({ TEMPERATURE_C: 'thermometer', DAILY_MAX_TEMPERATURE_C: 'sun', DAILY_RAIN_MM: 'rain', WIND_SPEED_KMH: 'wind', HUMIDITY_PERCENT: 'drop', ET0_MM: 'leaf' } as Record<string, string>)[metric] ?? 'leaf'; }
  conditionPreview(): string {
    const phrase = ({ GT: 'exceeds', GTE: 'is at least', LT: 'falls below', LTE: 'is at most' } as Record<string, string>)[this.ruleForm.operator] ?? 'matches';
    return `Notify me when ${this.metricInfo().label.toLowerCase()} ${phrase} ${this.ruleForm.threshold ?? '…'} ${this.metricInfo().unit}.`;
  }
  notificationResolved(item: EnvironmentNotification): boolean { return this.alerts().some(alert => alert.id === item.alertId && alert.status === 'RESOLVED'); }
  modalOpen(): boolean { return this.showRuleForm() || this.notificationOpen() || this.pendingDelete() !== null; }
  private focusDialog(id: string): void { setTimeout(() => document.getElementById(id)?.focus(), 0); }
  private restoreFocus(): void { setTimeout(() => this.focusReturn?.isConnected ? this.focusReturn.focus() : document.getElementById('workspace-heading')?.focus(), 0); }
  closeRuleForm(): void { if (this.busy()) return; this.showRuleForm.set(false); this.ruleValidation.set(''); this.restoreFocus(); }
  openNotifications(): void { this.focusReturn = document.activeElement as HTMLElement; this.notificationOpen.set(true); this.focusDialog('notification-heading'); }
  closeNotifications(): void { this.notificationOpen.set(false); this.restoreFocus(); }
  askDelete(kind: 'rule' | 'notification', id: string, name: string): void {
    this.focusReturn = document.activeElement as HTMLElement;
    this.pendingDelete.set({ kind, id, name }); this.focusDialog('cancel-delete');
  }
  cancelDelete(): void { this.pendingDelete.set(null); this.notificationOpen() ? this.focusDialog('notification-heading') : this.restoreFocus(); }
  @HostListener('document:keydown', ['$event'])
  onDialogKey(event: KeyboardEvent): void {
    if (!this.modalOpen()) { if (event.key === 'Escape') this.mobileNav.set(false); return; }
    if (event.key === 'Escape' && !this.busy()) {
      if (this.pendingDelete()) this.cancelDelete(); else if (this.notificationOpen()) this.closeNotifications(); else this.closeRuleForm();
      event.preventDefault(); return;
    }
    if (event.key === 'Tab') {
      const dialog = document.querySelector<HTMLElement>('.aw-dialog');
      const elements = dialog ? Array.from(dialog.querySelectorAll<HTMLElement>('button:not(:disabled), input:not(:disabled), select:not(:disabled), [tabindex="0"]')).filter(item => item.getClientRects().length > 0) : [];
      const first = elements[0], last = elements[elements.length - 1];
      if (first && !elements.includes(document.activeElement as HTMLElement)) { (event.shiftKey ? last : first).focus(); event.preventDefault(); }
      else if (first && event.shiftKey && document.activeElement === first) { last.focus(); event.preventDefault(); }
      else if (last && !event.shiftKey && document.activeElement === last) { first.focus(); event.preventDefault(); }
    }
  }
  newRule(): void {
    this.focusReturn = document.activeElement as HTMLElement; this.editingRule = null; this.ruleForm = this.emptyRule();
    this.ruleValidation.set(''); this.showRuleForm.set(true); this.managementError.set(''); this.focusDialog('condition-name');
  }
  async editRule(rule: AlertRule): Promise<void> {
    const farmId = this.selectedFarmId();
    try {
      const saved = await this.api<AlertRule>(`/farms/${farmId}/conditions/${rule.id}`);
      if (farmId !== this.selectedFarmId()) return;
      this.editingRule = saved;
      this.ruleForm = { name: saved.name, metric: saved.metric, operator: saved.operator, threshold: saved.threshold, enabled: saved.enabled };
      this.showRuleForm.set(true);
      this.focusReturn = document.activeElement as HTMLElement; this.ruleValidation.set(''); this.focusDialog('condition-name');
    } catch (error) { this.managementError.set(error instanceof Error ? error.message : 'Unable to retrieve this condition.'); }
  }
  private async api<T>(path: string, method = 'GET', body?: unknown): Promise<T> {
    const response = await this.gateway(`/api/ms2/api/v1/environment${path}`, {
      method, cache: 'no-store', signal: AbortSignal.timeout(10000),
      ...(body === undefined ? {} : { headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }),
    });
    if (!response.ok) {
      const problem = await response.json().catch(() => ({}));
      throw new Error(problem.detail || (response.status === 409 ? 'This rule changed. Reload before editing.'
        : `Request failed (HTTP ${response.status}). Check MS2 and Gateway, then retry.`));
    }
    return response.status === 204 ? undefined as T : await response.json() as T;
  }
  async loadManagement(farmId = this.selectedFarmId()): Promise<void> {
    const request = ++this.managementRequest;
    this.managementLoading.set(true);
    this.managementError.set('');
    try {
      const query = `?farmId=${encodeURIComponent(farmId)}`;
      const [rules, alerts, notifications, count] = await Promise.all([
        this.api<AlertRule[]>(`/farms/${farmId}/conditions`),
        this.api<EnvironmentalAlert[]>(`/farms/${farmId}/alerts`),
        this.api<EnvironmentNotification[]>(`/notifications${query}`),
        this.api<{ count: number }>(`/notifications/unread-count${query}`),
      ]);
      if (request === this.managementRequest && farmId === this.selectedFarmId()) {
        this.rules.set(rules); this.alerts.set(alerts); this.notifications.set(notifications); this.unreadCount.set(count.count);
      }
    } catch (error) {
      if (request === this.managementRequest) this.managementError.set(error instanceof Error ? error.message : 'Could not load workspace data.');
    } finally { if (request === this.managementRequest) this.managementLoading.set(false); }
  }
  private async action(work: () => Promise<unknown>, message: string | (() => string)): Promise<void> {
    if (this.busy() || !this.selectedFarmId()) return;
    const farmId = this.selectedFarmId();
    this.busy.set(true); this.managementError.set(''); this.actionMessage.set('');
    try {
      await work();
      if (farmId === this.selectedFarmId()) {
        await this.loadManagement(farmId);
        if (this.managementError()) return;
        this.actionMessage.set(typeof message === 'function' ? message() : message);
        clearTimeout(this.toastTimer); this.toastTimer = setTimeout(() => this.actionMessage.set(''), 6500);
      }
    } catch (error) { this.managementError.set(error instanceof Error ? error.message : 'Request unavailable. Please retry.'); }
    finally { this.busy.set(false); }
  }
  async saveRule(): Promise<void> {
    this.ruleValidation.set('');
    const value = this.ruleForm.threshold;
    if (!this.ruleForm.name.trim() || this.ruleForm.name.trim().length > 80 || value === null || !Number.isFinite(value)
        || value < this.metricInfo().min || value > this.metricInfo().max
        || Math.abs(value * 1000 - Math.round(value * 1000)) > 0.000001) {
      this.ruleValidation.set(`Enter a condition name (1–80 characters) and a threshold between ${this.metricInfo().min} and ${this.metricInfo().max} ${this.metricInfo().unit}, with at most 3 decimals.`); return;
    }
    const editing = this.editingRule;
    const body = { ...this.ruleForm, name: this.ruleForm.name.trim(), version: editing?.version };
    const previousAlertIds = new Set(this.alerts().map(alert => alert.id));
    let saved: AlertRule | null = null;
    await this.action(async () => {
      saved = await this.api<AlertRule>(`/farms/${this.selectedFarmId()}/conditions${editing ? '/' + editing.id : ''}`, editing ? 'PUT' : 'POST', body);
      this.editingRule = saved;
      this.showRuleForm.set(false);
      try { await this.api(`/farms/${this.selectedFarmId()}/evaluate`, 'POST'); }
      catch { await this.loadManagement(); throw new Error('Your condition was saved, but weather could not be checked. Use Evaluate Weather to retry.'); }
    }, () => this.conditionResult(saved!, previousAlertIds));
    if (!this.showRuleForm()) this.restoreFocus();
  }
  async toggleRule(rule: AlertRule): Promise<void> {
    const previousAlertIds = new Set(this.alerts().map(alert => alert.id));
    let saved: AlertRule | null = null;
    await this.action(async () => {
      saved = await this.api<AlertRule>(`/farms/${this.selectedFarmId()}/conditions/${rule.id}`, 'PUT', { ...rule, enabled: !rule.enabled });
      if (saved.enabled) {
        try { await this.api(`/farms/${this.selectedFarmId()}/evaluate`, 'POST'); }
        catch { await this.loadManagement(); throw new Error('Condition enabled, but weather could not be checked. Use Evaluate Weather to retry.'); }
      }
    }, () => this.conditionResult(saved!, previousAlertIds));
  }
  async evaluate(): Promise<void> {
    let summary = '';
    await this.action(async () => {
      const result = await this.api<{ generated: number; resolved: number; skippedMissing: number }>(`/farms/${this.selectedFarmId()}/evaluate`, 'POST');
      summary = `Weather checked: ${result.generated} new alert(s) and notification(s), ${result.resolved} resolved. Existing active alerts are not duplicated.${result.skippedMissing ? ' Some conditions could not be checked because observations are missing.' : ''}`;
    }, () => summary);
  }
  async acknowledge(id: string): Promise<void> { await this.action(() => this.api(`/alerts/${id}/acknowledge`, 'PATCH'), 'Alert acknowledged.'); }
  async markRead(id: string): Promise<void> { await this.action(() => this.api(`/notifications/${id}/read`, 'PATCH'), 'Notification marked as read.'); if (this.notificationOpen()) this.focusDialog('notification-heading'); }
  async markAllRead(): Promise<void> { await this.action(() => this.api(`/notifications/read-all?farmId=${this.selectedFarmId()}`, 'PATCH'), 'All notifications for this farm marked as read.'); }
  async confirmDelete(): Promise<void> {
    const item = this.pendingDelete(); if (!item) return;
    this.pendingDelete.set(null);
    await this.action(() => this.api(item.kind === 'rule' ? `/farms/${this.selectedFarmId()}/conditions/${item.id}` : `/notifications/${item.id}`, 'DELETE'),
      item.kind === 'rule' ? 'Weather condition deleted. Its alerts and notifications are preserved.' : 'Notification deleted.');
    this.notificationOpen() ? this.focusDialog('notification-heading') : this.restoreFocus();
  }

  ngOnInit(): void {
    if (this.isWorkspace()) {
      this.readSection();
      void this.loadEnvironment();
    }
  }

  // Preserve links to the original workspace anchor as well as the dedicated page URL.
  @HostListener('window:hashchange')
  onHashChange(): void {
    const wasWorkspace = this.isWorkspace();
    this.isWorkspace.set(this.workspaceLocation());
    if (this.isWorkspace()) this.readSection();
    if (this.isWorkspace() && !wasWorkspace) {
      void this.refresh();
      void this.loadEnvironment();
    }
  }

  private workspaceLocation(): boolean {
    return window.location.pathname.replace(/\/$/, '') === '/ms2-environment'
      || window.location.hash === '#ms2-environment';
  }

  selectFarm(farmId: string): void {
    this.selectedFarmId.set(farmId);
    ++this.managementRequest;
    this.rules.set([]); this.alerts.set([]); this.notifications.set([]); this.unreadCount.set(0);
    this.showRuleForm.set(false); this.pendingDelete.set(null); this.actionMessage.set(''); this.managementError.set('');
    this.conditionSearch.set(''); this.conditionFilter.set('all'); this.ruleValidation.set('');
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
        if (!farms.length) throw new Error('No demonstration farms are available. Please retry.');
        this.farms.set(farms);
        if (!this.selectedFarmId()) this.selectedFarmId.set(farms[0].id);
      }
      const farmId = this.selectedFarmId();
      const response = await this.gateway(`/api/ms2/api/v1/environment/farms/${encodeURIComponent(farmId)}/weather`, {
        cache: 'no-store', signal: AbortSignal.timeout(8000),
      });
      if (!response.ok) {
        throw new Error(response.status === 404
          ? 'No demonstration data was found for this farm.'
          : response.status >= 500
            ? 'MS2 or Gateway is currently unavailable. Please try again.'
            : `The environmental API returned an error (HTTP ${response.status}).`);
      }
      const data = await response.json() as PlotEnvironment;
      if (!data || data.plotId !== this.selectedFarm()?.plotId || data.demoData !== true || !data.notice
          || !data.weatherSnapshot || !data.climateSummary || !data.soilObservation) {
        throw new Error('The service returned an unexpected environmental response. Please try again.');
      }
      // A slower response for a previously selected plot must not replace the current selection.
      if (request === this.environmentRequest) { this.environment.set(data); await this.loadManagement(farmId); }
    } catch (error) {
      if (request === this.environmentRequest) {
        this.environmentError.set(error instanceof TypeError || (error instanceof Error && error.name === 'TimeoutError')
          ? 'Could not reach MS2 through Gateway. Check that the applications are running, then retry.'
          : error instanceof SyntaxError
            ? 'The service returned an invalid response. Please try again.'
            : error instanceof Error ? error.message : 'Unable to load environmental information.');
      }
    } finally {
      if (request === this.environmentRequest) this.environmentLoading.set(false);
    }
  }

  async refresh(): Promise<void> {
    this.checking.set(true);
    this.services.update((services) =>
      services.map((service) => ({ ...service, status: 'CHECKING', response: '' })),
    );

    const results = await Promise.all(this.services().map(async (service): Promise<ServiceStatus> => {
      const response = await this.readResponse(`/api/ms${service.id}/hello`, 'text/plain');
      return { ...service, status: response ? 'ONLINE' : 'OFFLINE', response };
    }));
    this.services.set(results);
    this.checking.set(false);
  }

  private gateway(path: string, options: RequestInit): Promise<Response> {
    if (!path.startsWith('/api/')) throw new Error('Expected a Gateway route');
    const headers = new Headers(options.headers);
    const access = token();
    if (access) headers.set('Authorization', 'Bearer ' + access);
    return fetch(path, { ...options, headers });
  }

  private async readResponse(url: string, mediaType: string): Promise<string> {
    try {
      const response = await this.gateway(url, { cache: 'no-store', signal: AbortSignal.timeout(3000) });
      if (response.ok && response.headers.get('content-type')?.startsWith(mediaType)) {
        return await response.text();
      }
    } catch {
      // A network error or timeout leaves the service offline.
    }
    return '';
  }
}
