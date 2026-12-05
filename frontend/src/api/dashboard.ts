import { apiClient } from './client';
import type { OrganizationDashboard, PersonalDashboard, ProjectDashboard } from '../types';

export const dashboardApi = {
  getMine: async (): Promise<PersonalDashboard> => {
    const response = await apiClient.get<PersonalDashboard>('/me/dashboard');
    return response.data;
  },
  getProject: async (projectId: string): Promise<ProjectDashboard> => {
    const response = await apiClient.get<ProjectDashboard>(`/projects/${projectId}/dashboard`);
    return response.data;
  },
  getOrganization: async (organizationId: string): Promise<OrganizationDashboard> => {
    const response = await apiClient.get<OrganizationDashboard>(
      `/organizations/${organizationId}/dashboard`
    );
    return response.data;
  },
};
