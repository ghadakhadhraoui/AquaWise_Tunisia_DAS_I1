import { Component, OnInit, signal } from '@angular/core';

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

@Component({
  selector: 'app-root',
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App implements OnInit {
  readonly services = signal<ServiceStatus[]>(
    serviceNames.map((name, index) => ({ id: index + 1, name, status: 'CHECKING', response: '' })),
  );
  readonly checking = signal(false);

  ngOnInit(): void {
    void this.refresh();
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

  private async readResponse(url: string, mediaType: string): Promise<string> {
    try {
      const response = await fetch(url, { cache: 'no-store', signal: AbortSignal.timeout(3000) });
      if (response.ok && response.headers.get('content-type')?.startsWith(mediaType)) {
        return await response.text();
      }
    } catch {
      // A network error or timeout leaves the service offline.
    }
    return '';
  }
}
