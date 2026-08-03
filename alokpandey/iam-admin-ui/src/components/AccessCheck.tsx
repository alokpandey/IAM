import React, { useState, useEffect } from 'react';
import iamService, { AuthConfig, AuthorizationResponse } from '../services/iamService';

interface AccessCheckProps {
  config: AuthConfig;
}

const AccessCheck: React.FC<AccessCheckProps> = ({ config }) => {
  const [userId, setUserId] = useState(iamService.ALOK_USER_ID);
  const [resourceId, setResourceId] = useState(iamService.PRIME_ORG_ID);
  const [action, setAction] = useState('helios.device.read');
  const [result, setResult] = useState<AuthorizationResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [availablePermissions, setAvailablePermissions] = useState<string[]>([]);

  // Fetch all available permissions from roles on component mount
  useEffect(() => {
    const fetchPermissions = async () => {
      try {
        console.log('Fetching roles from API...');
        const response = await fetch(`http://localhost:3001/api/iam/roles`);
        const roles = await response.json();
        console.log('Fetched roles:', roles.length);

        // Extract unique permissions from all roles
        const permissionsSet = new Set<string>();
        roles.forEach((role: any) => {
          if (role.permissions && Array.isArray(role.permissions)) {
            role.permissions.forEach((perm: any) => {
              if (perm.permissionAction) {
                permissionsSet.add(perm.permissionAction);
              }
            });
          }
        });

        const uniquePermissions = Array.from(permissionsSet).sort();
        console.log('Unique permissions found:', uniquePermissions.length);
        console.log('First 10 permissions:', uniquePermissions.slice(0, 10));
        setAvailablePermissions(uniquePermissions);
      } catch (err) {
        console.error('Failed to fetch permissions:', err);
      }
    };

    fetchPermissions();
  }, []);

  const handleCheckAccess = async () => {
    if (!userId.trim() || !resourceId.trim() || !action.trim()) {
      setError('User ID, Resource ID, and Action are required');
      return;
    }
    setLoading(true);
    setError('');
    setResult(null);
    try {
      const response = await iamService.checkAccess(config, {
        userId,
        resourceId,
        action,
      });
      setResult(response);
    } catch (err: any) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="section">
      <h2>Check Access</h2>
      <p>Test whether a user has permission to perform an action on a resource</p>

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

        <div className="form-group">
          <label>Action:</label>
          <select
            value={action}
            onChange={(e) => setAction(e.target.value)}
            className="input"
          >
            <option value="">Select a permission...</option>
            {availablePermissions.map((permission) => (
              <option key={permission} value={permission}>
                {permission}
              </option>
            ))}
          </select>
        </div>

        <button onClick={handleCheckAccess} disabled={loading} className="button">
          {loading ? 'Checking...' : 'Check Access'}
        </button>
      </div>

      {error && <div className="error">{error}</div>}

      {result && (
        <div className="result-section">
          <h3>Authorization Result</h3>
          <div className={result.allowed ? 'result-allowed' : 'result-denied'}>
            <div className="result-row">
              <span className="result-label">Access:</span>
              <span className="result-value">{result.allowed ? 'ALLOWED' : 'DENIED'}</span>
            </div>
            <div className="result-row">
              <span className="result-label">Reason:</span>
              <span className="result-value">{result.reason}</span>
            </div>
            <div className="result-row">
              <span className="result-label">User ID:</span>
              <span className="result-value mono">{result.userId}</span>
            </div>
            <div className="result-row">
              <span className="result-label">Resource ID:</span>
              <span className="result-value mono">{result.resourceId}</span>
            </div>
            <div className="result-row">
              <span className="result-label">Action:</span>
              <span className="result-value">{result.action}</span>
            </div>
          </div>
        </div>
      )}

      <div className="info-section">
        <h4>Quick Reference - PRIME-GROUP Organization</h4>
        <table className="table">
          <tbody>
            <tr>
              <td><strong>User (Alok)</strong></td>
              <td className="mono">{iamService.ALOK_USER_ID}</td>
            </tr>
            <tr>
              <td><strong>Executives Group</strong></td>
              <td className="mono">{iamService.EXEC_GROUP_ID}</td>
            </tr>
            <tr>
              <td><strong>Executive Role</strong></td>
              <td className="mono">{iamService.EXEC_ROLE_ID}</td>
            </tr>
            <tr>
              <td><strong>Organization Resource</strong></td>
              <td className="mono">{iamService.PRIME_ORG_ID}</td>
            </tr>
            <tr>
              <td><strong>Sample Action</strong></td>
              <td className="mono">helios.device.read</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  );
};

export default AccessCheck;

