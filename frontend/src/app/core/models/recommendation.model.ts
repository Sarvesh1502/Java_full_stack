import { Job } from './job.model';

export interface JobRecommendation {
  job: Job;
  /** 0..1 — share of the job's required skills the student already has. */
  matchScore: number;
  eligible: boolean;
  matchedSkills?: string[];
  missingSkills?: string[];
  ineligibilityReasons?: string[];
}
