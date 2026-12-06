import { apiClient } from "./client";
import type {
  Organization,
  OrganizationPageResponse,
  CreateOrganizationDto,
  MemberPageResponse,
  MemberResponse,
  UpdateMemberRoleDto,
  InvitationPageResponse,
  InviteMemberDto,
  InvitationResponse,
  ReceivedInvitation,
} from "../types";

const normalizeOrganizationRole = (role?: string): string | undefined => {
  if (role === "ORGANIZATION_OWNER") return "OWNER";
  if (role === "ADMIN") return "ADMIN";
  if (role === "MEMBER") return "MEMBER";
  return role;
};

const normalizeOrganization = (organization: Organization): Organization => ({
  ...organization,
  myRole: normalizeOrganizationRole(organization.myRole),
  role: normalizeOrganizationRole(organization.role),
});

export const organizationApi = {
  list: async (page = 0, size = 10): Promise<OrganizationPageResponse> => {
    const res = await apiClient.get<OrganizationPageResponse>("/organizations", {
      params: { page, size },
    });
    return {
      ...res.data,
      content: res.data.content.map(normalizeOrganization),
    };
  },
  getById: async (id: string): Promise<Organization> => {
    const res = await apiClient.get<Organization>(`/organizations/${id}`);
    return normalizeOrganization(res.data);
  },
  create: async (dto: CreateOrganizationDto): Promise<Organization> => {
    const res = await apiClient.post<Organization>("/organizations", dto);
    return res.data;
  },
  delete: async (id: string, password: string): Promise<void> => {
    await apiClient.delete(`/organizations/${id}`, {
      data: { password },
    });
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
    return {
      ...res.data,
      content: res.data.content.map((member) => ({
        ...member,
        role: normalizeOrganizationRole(member.role) ?? "MEMBER",
      })),
    };
  },
  updateMemberRole: async (
    id: string,
    userId: string,
    dto: UpdateMemberRoleDto
  ): Promise<void> => {
    const backendRole =
      dto.role === "OWNER"
        ? "ORGANIZATION_OWNER"
        : dto.role === "ADMIN"
        ? "MEMBER"
        : dto.role;
    await apiClient.patch(`/organizations/${id}/members/${userId}`, {
      role: backendRole,
    });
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
  listReceivedInvitations: async (): Promise<ReceivedInvitation[]> => {
    const res = await apiClient.get<ReceivedInvitation[]>("/invitations/received");
    return res.data;
  },
  acceptReceivedInvitation: async (invitationId: string): Promise<MemberResponse> => {
    const res = await apiClient.post<MemberResponse>(
      `/invitations/${invitationId}/accept`
    );
    return res.data;
  },
  rejectReceivedInvitation: async (invitationId: string): Promise<void> => {
    await apiClient.post(`/invitations/${invitationId}/reject`);
  },
  revokeInvitation: async (
    id: string,
    invitationId: string
  ): Promise<void> => {
    await apiClient.delete(`/organizations/${id}/invitations/${invitationId}`);
  },
  acceptInvitation: async (token: string): Promise<MemberResponse> => {
    const res = await apiClient.post<MemberResponse>(
      `/organizations/invitations/${token}/accept`
    );
    return res.data;
  },
  rejectInvitation: async (token: string): Promise<void> => {
    await apiClient.post(`/organizations/invitations/${token}/reject`);
  },
};

