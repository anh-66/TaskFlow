import React from 'react';
import { useNavigate } from 'react-router-dom';
import { useLanguage } from '../../i18n/LanguageContext';

const ErrorPage403: React.FC = () => {
  const navigate = useNavigate();
  const { text } = useLanguage();
  return (
    <div className="flex flex-col items-center justify-center min-h-screen bg-gray-50 p-4">
      <h1 className="text-4xl font-bold text-red-600 mb-4">{text("403 – Không có quyền", "403 – Access denied")}</h1>
      <p className="text-lg text-gray-700 mb-6">
        {text("Bạn không có quyền truy cập vào tài nguyên này.", "You do not have permission to access this resource.")}
      </p>
      <div className="flex gap-4">
        <button
          onClick={() => navigate(-1)}
          className="px-4 py-2 bg-blue-700 text-white rounded hover:bg-blue-800 transition"
        >
          {text("Quay lại", "Go back")}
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

export default ErrorPage403;
