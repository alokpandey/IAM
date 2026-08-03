import React, { useState, useEffect } from 'react';
import iamService from '../services/iamService';

interface ConfigurationProps {
  onConfigUpdate: (tenantId: string, token: string) => void;
}

const Configuration: React.FC<ConfigurationProps> = ({ onConfigUpdate }) => {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [tokenStatus, setTokenStatus] = useState('');

  useEffect(() => {
    handleGetToken();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleGetToken = async () => {
    setLoading(true);
    setError('');
    setSuccess('');
    setTokenStatus('Obtaining access token...');
    try {
      const token = await iamService.getToken();
      onConfigUpdate(iamService.PRIME_TENANT_ID, token);
      setSuccess('Token obtained successfully. Ready to use all features.');
      setTokenStatus('Token active (valid for 1 hour)');
    } catch (err: any) {
      setError(err.message);
      setTokenStatus('Token failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="section">
      <h2>Configuration</h2>
      <p>Hardcoded for PRIME-GROUP organization using Service Principal authentication.</p>

      <div className="info-section">
        <h4>System Configuration</h4>
        <table className="table">
          <tbody>
            <tr>
              <td><strong>Organization</strong></td>
              <td>PRIME-GROUP</td>
            </tr>
            <tr>
              <td><strong>Tenant ID</strong></td>
              <td className="mono">{iamService.PRIME_TENANT_ID}</td>
            </tr>
            <tr>
              <td><strong>Org Resource ID</strong></td>
              <td className="mono">{iamService.PRIME_ORG_ID}</td>
            </tr>
            <tr>
              <td><strong>Authentication</strong></td>
              <td>Service Principal (bca3e3f4-473a-49da-9631-6e7b3aba7b4a)</td>
            </tr>
            <tr>
              <td><strong>Token Status</strong></td>
              <td>{tokenStatus}</td>
            </tr>
          </tbody>
        </table>
      </div>

      <button onClick={handleGetToken} disabled={loading} className="button">
        {loading ? 'Getting Token...' : 'Refresh Access Token'}
      </button>

      {error && <div className="error">{error}</div>}
      {success && <div className="success">{success}</div>}

      <div className="info-section">
        <h4>Quick Reference IDs</h4>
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
              <td><strong>Sample Action</strong></td>
              <td className="mono">helios.device.read</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  );
};

export default Configuration;

