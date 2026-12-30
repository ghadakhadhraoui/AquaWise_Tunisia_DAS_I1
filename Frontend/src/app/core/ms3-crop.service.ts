import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, throwError } from 'rxjs';
import { catchError, map, timeout } from 'rxjs/operators';

export const MS3_BASE_PATH = '/api/ms3/api/v1';

// API Response Types
export interface CropProfile {
  id: number;
  name: string;
  source: string;
  description?: string;
  localNote?: string;
  kcStages: KcStage[];
}

export interface KcStage {
  id: number;
  cropId: number;
  stage: string;
  kc: number;
  daysFrom?: number;
  daysTo?: number;
}

export interface CropAssessment {
  id: number;
  cropId: number;
  plotId: string;
  status: string;
  reason: string;
  plantingDate?: string;
}

export interface Planting {
  id: number;
  plotId: string;
  cropId: number;
  plantedOn: string;
  harvestedOn?: string;
}

export interface ActiveCrop {
  plotId: string;
  cropId: number;
  cropName: string;
  plantedOn: string;
  daysSincePlanting: number;
  currentStage: string;
  kc: number;
  et0: number;
  et: number;
  source: string;
}

export interface DailyKc {
  plotId: string;
  cropId: number;
  cropName: string;
  plantedOn: string;
  daysSincePlanting: number;
  stage: string;
  kc: number;
}

export interface PageResponse<T> {
  content: T[];
  pageable: {
    pageNumber: number;
    pageSize: number;
    totalElements: number;
  };
}

@Injectable({ providedIn: 'root' })
export class Ms3CropService {
  private readonly http = inject(HttpClient);

  /**
   * Get all crop profiles with their Kc stages
   */
  getCropCatalogue(): Observable<CropProfile[]> {
    return this.http.get<CropProfile[]>(`${MS3_BASE_PATH}/crops`).pipe(
      timeout(8000),
      this.validateResponse(),
      catchError(this.handleError)
    );
  }

  /**
   * Search crops by name with pagination
   */
  searchCrops(query: string, pageNumber: number = 0, pageSize: number = 20): Observable<PageResponse<CropProfile>> {
    const params = new HttpParams({
      fromObject: {
        query: query || '',
        page: pageNumber,
        size: pageSize,
        sort: 'name,asc'
      }
    });
    return this.http.get<PageResponse<CropProfile>>(`${MS3_BASE_PATH}/crops/search`, { params }).pipe(
      timeout(8000),
      this.validateResponse(),
      catchError(this.handleError)
    );
  }

  /**
   * Get a single crop with all its Kc stages
   */
  getCrop(cropId: number): Observable<CropProfile> {
    return this.http.get<CropProfile>(`${MS3_BASE_PATH}/crops/${cropId}`).pipe(
      timeout(8000),
      this.validateResponse(),
      catchError(this.handleError)
    );
  }

  /**
   * Get all Kc stages for a crop
   */
  getCropStages(cropId: number): Observable<KcStage[]> {
    return this.http.get<KcStage[]>(`${MS3_BASE_PATH}/crops/${cropId}/kc-stages`).pipe(
      timeout(8000),
      this.validateResponse(),
      catchError(this.handleError)
    );
  }

  /**
   * Get a specific Kc stage for a crop
   */
  getKcStage(cropId: number, stage: string): Observable<KcStage> {
    return this.http.get<KcStage>(`${MS3_BASE_PATH}/crops/${cropId}/kc-stages/${encodeURIComponent(stage)}`).pipe(
      timeout(8000),
      this.validateResponse(),
      catchError(this.handleError)
    );
  }

  /**
   * Create a crop suitability assessment
   */
  assessCrop(plotId: string, cropId: number): Observable<CropAssessment> {
    return this.http.post<CropAssessment>(`${MS3_BASE_PATH}/crop-assessments`, {
      plotId,
      cropId
    }).pipe(
      timeout(8000),
      this.validateResponse(),
      catchError(this.handleError)
    );
  }

  /**
   * Get all assessments for a plot
   */
  getPlotAssessments(plotId: string): Observable<CropAssessment[]> {
    return this.http.get<CropAssessment[]>(`${MS3_BASE_PATH}/crop-assessments/plots/${plotId}`).pipe(
      timeout(8000),
      this.validateResponse(),
      catchError(this.handleError)
    );
  }

  /**
   * Create a new planting record
   */
  createPlanting(plotId: string, cropId: number, plantedOn: string): Observable<Planting> {
    return this.http.post<Planting>(`${MS3_BASE_PATH}/plantings`, {
      plotId,
      cropId,
      plantedOn
    }).pipe(
      timeout(8000),
      this.validateResponse(),
      catchError(this.handleError)
    );
  }

  /**
   * Get planting history for a plot
   */
  getPlantingHistory(plotId: string): Observable<Planting[]> {
    return this.http.get<Planting[]>(`${MS3_BASE_PATH}/plantings/plots/${plotId}`).pipe(
      timeout(8000),
      this.validateResponse(),
      catchError(this.handleError)
    );
  }

  /**
   * Get active crop with current Kc and ET for a plot
   */
  getActiveCrop(plotId: string, et0: number = 6): Observable<ActiveCrop> {
    const params = new HttpParams({ fromObject: { et0: et0.toString() } });
    return this.http.get<ActiveCrop>(`${MS3_BASE_PATH}/crops/plots/${plotId}/active`, { params }).pipe(
      timeout(8000),
      this.validateResponse(),
      catchError(this.handleError)
    );
  }

  /**
   * Get daily Kc information for a plot (required by MS4)
   */
  getDailyKc(plotId: string): Observable<DailyKc> {
    return this.http.get<DailyKc>(`${MS3_BASE_PATH}/crops/plots/${plotId}/daily-kc`).pipe(
      timeout(8000),
      this.validateResponse(),
      catchError(this.handleError)
    );
  }

  /**
   * Shared response validation operator
   */
  private validateResponse<T>() {
    return map((result: T) => {
      if (!result) {
        throw new Error('Empty response from MS3 service');
      }
      return result;
    });
  }

  /**
   * Shared error handler
   */
  private handleError(error: any) {
    let errorMsg = 'An error occurred in the Crop service';

    if (error.error instanceof ErrorEvent) {
      // Client-side error
      errorMsg = `Error: ${error.error.message}`;
    } else if (error.status) {
      // Server-side error
      switch (error.status) {
        case 400:
          errorMsg = 'Invalid request. Please check your input.';
          break;
        case 401:
          errorMsg = 'You are not authenticated. Please log in.';
          break;
        case 403:
          errorMsg = 'You do not have permission to access this resource.';
          break;
        case 404:
          errorMsg = 'The requested resource was not found.';
          break;
        case 503:
          errorMsg = 'The crop service is temporarily unavailable. Please try again later.';
          break;
        case 500:
          errorMsg = 'Server error. Please try again later.';
          break;
        default:
          errorMsg = `Error: ${error.status} - ${error.statusText}`;
      }
    }

    console.error(errorMsg, error);
    return throwError(() => new Error(errorMsg));
  }
}

