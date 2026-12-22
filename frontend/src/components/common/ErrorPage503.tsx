import React from 'react';
import { useNavigate } from 'react-router-dom';
import { useLanguage } from '../../i18n/LanguageContext';

const ErrorPage503: React.FC = () => {
  const navigate = useNavigate();
  const { text } = useLanguage();
  const handleRetry = () => {
    // Simple reload of current location
    window.location.reload();
  };
  return (
    <div className="flex flex-col items-center justify-center min-h-screen bg-gray-50 p-4">
      <h1 className="text-4xl font-bold text-red-600 mb-4">{text("503 – Hệ thống đang bận", "503 – Service unavailable")}</h1>
      <p className="text-lg text-gray-700 mb-6">{text("Vui lòng thử lại sau.", "Please try again later.")}</p>
      <div className="flex gap-4">
        <button
          onClick={handleRetry}
          className="px-4 py-2 bg-blue-700 text-white rounded hover:bg-blue-800 transition"
        >
          {text("Thử lại", "Try again")}
        </button>
        <button
          onClick={() => navigate('/')}
          className="px-4 py-2 bg-gray-300 text-gray-800 rounded hover:bg-gray-400 transition"
        >
          {text("Trang chủ", "Home")}
        </button>
      </div>
    </div>
  );
};

export default ErrorPage503;
