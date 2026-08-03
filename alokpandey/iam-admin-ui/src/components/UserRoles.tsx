import React, { useState, useEffect } from 'react';
import iamService, { AuthConfig, RoleAssignment, Role } from '../services/iamService';

interface UserRolesProps {
  config: AuthConfig;
}

const UserRoles: React.FC<UserRolesProps> = ({ config }) => {
  const [userId, setUserId] = useState(iamService.ALOK_USER_ID);
  const [roleId, setRoleId] = useState(iamService.EXEC_ROLE_ID);
  const [resourceId, setResourceId] = useState(iamService.PRIME_ORG_ID);
  const [assignments, setAssignments] = useState<RoleAssignment[]>([]);
  const [availableRoles, setAvailableRoles] = useState<Role[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  useEffect(() => {
    loadAvailableRoles();
  }, []);

  const loadAvailableRoles = async () => {
    try {
      const roles = await iamService.getRoles();
      setAvailableRoles(roles);
    } catch (err: any) {
      setError(`Failed to load roles: ${err.message}`);
    }
  };

  const loadUserRoles = async () => {
    if (!userId.trim()) {
      setError('User ID is required');
      return;
    }
    setLoading(true);
    setError('');
    try {
      const data = await iamService.getUserRoleAssignments(config, userId);
      setAssignments(data);
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleAssignRole = async () => {
    if (!userId.trim() || !roleId.trim() || !resourceId.trim()) {
      setError('User ID, Role ID, and Resource ID are required');
      return;
    }
    setLoading(true);
    setError('');
    setSuccess('');
    try {
      await iamService.assignRoleToUser(config, userId, roleId, resourceId);
      setSuccess('Role assigned successfully');
      setRoleId('');
      setResourceId('');
      await loadUserRoles();
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleRevokeRole = async (assignmentId: string) => {
    if (!window.confirm('Are you sure you want to revoke this role assignment?')) {
      return;
    }
    setLoading(true);
    setError('');
    setSuccess('');
    try {
      await iamService.revokeRoleAssignment(config, assignmentId);
      setSuccess('Role assignment revoked successfully');
      await loadUserRoles();
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="section">
      <h2>User Direct Role Assignments</h2>

      <div className="form-section">
        <div className="form-group">
          <label>User ID:</label>
          <input
            type="text"
            value={userId}
            onChange={(e) => setUserId(e.target.value)}
            placeholder="Alok User ID"
            className="input"
          />
        </div>
        <button onClick={loadUserRoles} disabled={loading} className="button-secondary">
          Load User Roles
        </button>
      </div>

      <div className="form-section">
        <h3>Assign Role to User</h3>
        <div className="form-group">
          <label>Role:</label>
          <select
            value={roleId}
            onChange={(e) => setRoleId(e.target.value)}
            className="input"
          >
            <option value="">Select a role...</option>
            {availableRoles.map(role => (
              <option key={role.roleId} value={role.roleId}>
                {role.roleName} - {role.description}
              </option>
            ))}
          </select>
        </div>
        <div className="form-group">
          <label>Resource ID:</label>
          <input
            type="text"
            value={resourceId}
            onChange={(e) => setResourceId(e.target.value)}
            placeholder="PRIME-GROUP Org ID"
            className="input"
          />
        </div>
        <button onClick={handleAssignRole} disabled={loading} className="button">
          Assign Role
        </button>
      </div>

      {error && <div className="error">{error}</div>}
      {success && <div className="success">{success}</div>}

      <div className="table-section">
        <h3>Current Role Assignments</h3>
        
        {loading && <div>Loading...</div>}
        
        {!loading && assignments.length === 0 && userId && <div>No role assignments found</div>}
        
        {!loading && assignments.length > 0 && (
          <table className="table">
            <thead>
              <tr>
                <th>Role Name</th>
                <th>Resource ID</th>
                <th>Assigned At</th>
                <th>Assigned By</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {assignments.map(assignment => (
                <tr key={assignment.scopeAssignmentId}>
                  <td>{assignment.roleName}</td>
                  <td className="mono">{assignment.resourceId}</td>
                  <td>{new Date(assignment.assignedAtUTC).toLocaleString()}</td>
                  <td>{assignment.assignedBy}</td>
                  <td>
                    <button onClick={() => handleRevokeRole(assignment.scopeAssignmentId)} className="button-danger">
                      Revoke
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
};

export default UserRoles;

