import { apiClient } from "./client";
import type {
  Organization,
  OrganizationPageResponse,
  CreateOrganizationDto,
  MemberPageResponse,
  UpdateMemberRoleDto,
  InvitationPageResponse,
  InviteMemberDto,
  InvitationResponse,
} from "../types";

export const organizationApi = {
  list: async (page = 0, size = 10): Promise<OrganizationPageResponse> => {
    const res = await apiClient.get<OrganizationPageResponse>("/organizations", {
      params: { page, size },
    });
    return res.data;
  },
  getById: async (id: string): Promise<Organization> => {
    const res = await apiClient.get<Organization>(`/organizations/${id}`);
    return res.data;
  },
  create: async (dto: CreateOrganizationDto): Promise<Organization> => {
    const res = await apiClient.post<Organization>("/organizations", dto);
    return res.data;
  },
  listMembers: async (
    id: string,
    page = 0,
    size = 50
  ): Promise<MemberPageResponse> => {
    const res = await apiClient.get<MemberPageResponse>(
      `/organizations/${id}/members`,
      { params: { page, size } }
    );
    return res.data;
  },
  updateMemberRole: async (
    id: string,
    userId: string,
    dto: UpdateMemberRoleDto
  ): Promise<void> => {
    await apiClient.patch(`/organizations/${id}/members/${userId}`, dto);
  },
  removeMember: async (id: string, userId: string): Promise<void> => {
    await apiClient.delete(`/organizations/${id}/members/${userId}`);
  },
  listInvitations: async (
    id: string,
    page = 0,
    size = 50
  ): Promise<InvitationPageResponse> => {
    const res = await apiClient.get<InvitationPageResponse>(
      `/organizations/${id}/invitations`,
      { params: { page, size } }
    );
    return res.data;
  },
  inviteMember: async (
    id: string,
    dto: InviteMemberDto
  ): Promise<InvitationResponse> => {
    const res = await apiClient.post<InvitationResponse>(
      `/organizations/${id}/invitations`,
      dto
    );
    return res.data;
  },
  revokeInvitation: async (
    id: string,
    invitationId: string
  ): Promise<void> => {
    await apiClient.delete(`/organizations/${id}/invitations/${invitationId}`);
  },
};

